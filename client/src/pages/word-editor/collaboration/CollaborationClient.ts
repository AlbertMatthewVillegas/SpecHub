import { Awareness, applyAwarenessUpdate, encodeAwarenessUpdate, removeAwarenessStates } from 'y-protocols/awareness'
import { applyUpdate, Doc, encodeStateAsUpdate, encodeStateVectorFromUpdate, mergeUpdates } from 'yjs'
import collaborationService, {
  CollaborationRequestError,
  isCollaborator,
  type Collaborator,
} from '../../../services/collaborationService'

/** Frame types, shared with the server's CollaborationHub. */
const FRAME_UPDATE = 0
const FRAME_AWARENESS = 1
const FRAME_COMPACTED = 2

const FIRST_RETRY_MS = 1000
const LAST_RETRY_MS = 15_000
/** The server pings every 15 s; a connection silent for this long is gone. */
const SILENCE_LIMIT_MS = 45_000

export type ConnectionStatus = 'connecting' | 'live' | 'offline'

export type SessionStart = {
  /** 'seed': this editor provides the content. 'join': the content is what the others are editing. */
  mode: 'seed' | 'join'
  sessionId: string
  headCommitId: string
  /** When the session started, by the server's clock. */
  startedAt: string
  /** This user was in the session before, so it already has what they shared then. */
  returning: boolean
  /** The shared content to join; null when seeding. */
  content: Uint8Array | null
}

export type CollaborationHandlers = {
  /** The first connection: connect the editor to the Yjs document. Return false to stay out of the session. */
  onStart: (start: SessionStart) => boolean
  onStatus: (status: ConnectionStatus) => void
  onPeers: (peers: Collaborator[]) => void
  /** A version was saved from the session. */
  onHead: (commitId: string, actorId: string | null, actorName: string | null) => void
  /** Everything edited here has reached the server. */
  onSynced: () => void
  /** The session's content no longer fits this editor's; the document must be loaded again. */
  onReset: () => void
  /** The user may no longer co-edit. */
  onDenied: (message: string) => void
}

type Init = Omit<SessionStart, 'content'> & { updates: number }

function text(message: Record<string, unknown>, key: string): string | null {
  const value = message[key]
  return typeof value === 'string' ? value : null
}

/**
 * Keeps a Yjs document in step with the other editors of a branch (FR-1.2). Edits made while disconnected stay in
 * the document and are merged when the connection returns.
 */
class CollaborationClient {
  readonly doc = new Doc()
  readonly awareness = new Awareness(this.doc)
  /** The session joined; null until the first connection. */
  sessionId: string | null = null

  private readonly documentId: string
  private readonly branchId: string
  private readonly getBaseCommitId: () => string | null
  private readonly handlers: CollaborationHandlers
  private socket: WebSocket | null = null
  /** The connection has exchanged content, so edits can be sent as they are made. */
  private ready = false
  private init: Init | null = null
  private initialUpdates: Uint8Array[] = []
  private sentUpdates = 0
  private acknowledgedUpdates = 0
  private retryMs = FIRST_RETRY_MS
  private retryTimer: number | undefined
  private silenceTimer: number | undefined
  private stopped = false

  constructor(
    documentId: string,
    branchId: string,
    getBaseCommitId: () => string | null,
    handlers: CollaborationHandlers,
  ) {
    this.documentId = documentId
    this.branchId = branchId
    this.getBaseCommitId = getBaseCommitId
    this.handlers = handlers
    this.doc.on('update', this.handleDocUpdate)
    this.awareness.on('update', this.handleAwarenessUpdate)
    window.addEventListener('online', this.handleOnline)
    window.addEventListener('offline', this.handleOffline)
  }

  /** Whether everything edited here has reached the server. */
  get isSynced(): boolean {
    return this.ready && this.sentUpdates === this.acknowledgedUpdates
  }

  connect() {
    void this.open()
  }

  /** Leaves the session for good. */
  destroy() {
    this.stop()
    window.removeEventListener('online', this.handleOnline)
    window.removeEventListener('offline', this.handleOffline)
    this.awareness.destroy()
    this.doc.destroy()
  }

  private stop() {
    this.stopped = true
    window.clearTimeout(this.retryTimer)
    this.dropSocket()
  }

  private dropSocket() {
    const socket = this.socket
    this.socket = null
    this.ready = false
    this.init = null
    this.initialUpdates = []
    window.clearTimeout(this.silenceTimer)
    socket?.close()
  }

  private async open() {
    window.clearTimeout(this.retryTimer)
    this.handlers.onStatus('connecting')
    let url: string
    try {
      url = await collaborationService.joinCoEditingSession({
        documentId: this.documentId,
        branchId: this.branchId,
        clientId: this.doc.clientID,
        baseCommitId: this.getBaseCommitId(),
        sessionId: this.sessionId,
      })
    } catch (error: unknown) {
      if (this.stopped) {
        return
      }
      if (error instanceof CollaborationRequestError && [401, 403, 404].includes(error.status)) {
        this.stop()
        this.handlers.onDenied(error.message)
        return
      }
      this.retry()
      return
    }
    if (this.stopped) {
      return
    }
    this.dropSocket()
    const socket = new WebSocket(url)
    socket.binaryType = 'arraybuffer'
    this.socket = socket
    this.sentUpdates = 0
    this.acknowledgedUpdates = 0
    this.watchForSilence()
    socket.onmessage = (event: MessageEvent<string | ArrayBuffer>) => {
      if (socket !== this.socket) {
        return
      }
      this.watchForSilence()
      if (typeof event.data === 'string') {
        this.receiveText(event.data)
      } else {
        this.receiveFrame(new Uint8Array(event.data))
      }
    }
    socket.onclose = () => {
      if (socket === this.socket) {
        this.lostConnection()
      }
    }
  }

  private lostConnection() {
    this.dropSocket()
    if (this.stopped) {
      return
    }
    const others = [...this.awareness.getStates().keys()].filter((clientId) => clientId !== this.doc.clientID)
    removeAwarenessStates(this.awareness, others, this)
    this.handlers.onPeers([])
    this.retry()
  }

  private retry() {
    this.handlers.onStatus('offline')
    window.clearTimeout(this.retryTimer)
    // Spread out, so editors do not all return at once after a server restart.
    this.retryTimer = window.setTimeout(() => void this.open(), this.retryMs * (0.75 + Math.random() / 2))
    this.retryMs = Math.min(this.retryMs * 2, LAST_RETRY_MS)
  }

  private watchForSilence() {
    window.clearTimeout(this.silenceTimer)
    this.silenceTimer = window.setTimeout(() => this.lostConnection(), SILENCE_LIMIT_MS)
  }

  private readonly handleOnline = () => {
    if (!this.stopped && this.socket === null) {
      this.retryMs = FIRST_RETRY_MS
      void this.open()
    }
  }

  private readonly handleOffline = () => {
    if (this.socket !== null) {
      this.lostConnection()
    }
  }

  private send(type: number, payload: Uint8Array) {
    if (this.socket?.readyState !== WebSocket.OPEN) {
      return
    }
    const frame = new Uint8Array(payload.length + 1)
    frame[0] = type
    frame.set(payload, 1)
    this.socket.send(frame)
    if (type === FRAME_UPDATE) {
      this.sentUpdates += 1
    }
  }

  private readonly handleDocUpdate = (update: Uint8Array, origin: unknown) => {
    if (origin !== this && this.ready) {
      this.send(FRAME_UPDATE, update)
    }
  }

  private readonly handleAwarenessUpdate = (_changes: unknown, origin: unknown) => {
    if (origin === 'local' && this.ready) {
      this.send(FRAME_AWARENESS, encodeAwarenessUpdate(this.awareness, [this.doc.clientID]))
    }
  }

  /** Sends this cursor again. Setting it anew makes it newer than any copy the others have already dropped. */
  private announceCursor() {
    const state = this.awareness.getLocalState()
    if (state !== null) {
      this.awareness.setLocalState(state)
    }
  }

  private receiveText(data: string) {
    const message = JSON.parse(data) as Record<string, unknown>
    switch (message.type) {
      case 'init':
        this.init = {
          mode: message.mode === 'seed' ? 'seed' : 'join',
          sessionId: text(message, 'sessionId') ?? '',
          headCommitId: text(message, 'headCommitId') ?? '',
          startedAt: text(message, 'startedAt') ?? '',
          returning: message.returning === true,
          updates: typeof message.updates === 'number' ? message.updates : 0,
        }
        this.initialUpdates = []
        this.startWhenComplete()
        break
      case 'ack':
        this.acknowledgedUpdates = typeof message.count === 'number' ? message.count : this.acknowledgedUpdates
        if (this.isSynced) {
          this.handlers.onSynced()
        }
        break
      case 'peers':
        this.receivePeers(Array.isArray(message.peers) ? message.peers.filter(isCollaborator) : [])
        break
      case 'head': {
        const commitId = text(message, 'commitId')
        if (commitId) {
          this.handlers.onHead(commitId, text(message, 'actorId'), text(message, 'actorName'))
        }
        break
      }
      case 'compact':
        this.send(FRAME_COMPACTED, encodeStateAsUpdate(this.doc))
        break
      case 'reset':
        this.stop()
        this.handlers.onReset()
        break
      case 'ping':
        this.socket?.send('{"type":"pong"}')
        break
    }
  }

  private receivePeers(peers: Collaborator[]) {
    const present = new Set(peers.map((peer) => peer.clientId))
    const gone = [...this.awareness.getStates().keys()]
      .filter((clientId) => clientId !== this.doc.clientID && !present.has(clientId))
    this.handlers.onPeers(peers)
    removeAwarenessStates(this.awareness, gone, this)
    // Someone may have just arrived, who has not been sent this cursor yet.
    this.announceCursor()
  }

  private receiveFrame(frame: Uint8Array) {
    const payload = frame.subarray(1)
    if (frame[0] === FRAME_AWARENESS) {
      applyAwarenessUpdate(this.awareness, payload, this)
    } else if (this.init) {
      this.initialUpdates.push(payload)
      this.startWhenComplete()
    } else {
      applyUpdate(this.doc, payload, this)
    }
  }

  /** Once all of the shared content has arrived, starts editing it, or merges it with edits made offline. */
  private startWhenComplete() {
    const init = this.init
    if (!init || this.initialUpdates.length < init.updates) {
      return
    }
    const content = init.mode === 'join' ? mergeUpdates(this.initialUpdates) : null
    this.init = null
    this.initialUpdates = []

    const isFirst = this.sessionId === null
    if (isFirst) {
      if (!this.handlers.onStart({ ...init, content })) {
        this.stop()
        return
      }
      this.sessionId = init.sessionId
    } else if (content) {
      applyUpdate(this.doc, content, this)
    }
    this.ready = true
    this.retryMs = FIRST_RETRY_MS
    if (content === null) {
      this.send(FRAME_UPDATE, encodeStateAsUpdate(this.doc))
    } else if (!isFirst) {
      this.send(FRAME_UPDATE, encodeStateAsUpdate(this.doc, encodeStateVectorFromUpdate(content)))
    }
    this.announceCursor()
    this.handlers.onStatus('live')
    if (!isFirst && init.headCommitId !== this.getBaseCommitId()) {
      this.handlers.onHead(init.headCommitId, null, null)
    }
  }
}

export default CollaborationClient
