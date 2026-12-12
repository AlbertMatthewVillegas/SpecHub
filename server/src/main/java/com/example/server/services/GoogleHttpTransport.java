package com.example.server.services;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import com.google.api.client.http.HttpTransport;
import com.google.api.client.http.LowLevelHttpRequest;
import com.google.api.client.http.LowLevelHttpResponse;

/**
 * Fetches Google's public keys with the given connect and read timeouts. The Google library makes that request itself
 * and always uses its own 20-second timeouts, so a transport is the only place to set shorter ones.
 */
final class GoogleHttpTransport extends HttpTransport {
	private final int connectTimeoutMillis;
	private final int readTimeoutMillis;

	GoogleHttpTransport(int connectTimeoutMillis, int readTimeoutMillis) {
		this.connectTimeoutMillis = connectTimeoutMillis;
		this.readTimeoutMillis = readTimeoutMillis;
	}

	@Override
	protected LowLevelHttpRequest buildRequest(String method, String url) throws IOException {
		HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
		connection.setRequestMethod(method);
		connection.setConnectTimeout(connectTimeoutMillis);
		connection.setReadTimeout(readTimeoutMillis);
		connection.setInstanceFollowRedirects(false);
		return new Request(connection);
	}

	private static final class Request extends LowLevelHttpRequest {
		private final HttpURLConnection connection;

		private Request(HttpURLConnection connection) {
			this.connection = connection;
		}

		@Override
		public void addHeader(String name, String value) {
			connection.addRequestProperty(name, value);
		}

		@Override
		public LowLevelHttpResponse execute() throws IOException {
			return new Response(connection, connection.getResponseCode());
		}
	}

	private static final class Response extends LowLevelHttpResponse {
		private final HttpURLConnection connection;
		private final int status;
		private final List<String> headerNames = new ArrayList<>();
		private final List<String> headerValues = new ArrayList<>();

		private Response(HttpURLConnection connection, int status) {
			this.connection = connection;
			this.status = status;
			connection.getHeaderFields().forEach((name, values) -> {
				if (name != null) {
					for (String value : values) {
						headerNames.add(name);
						headerValues.add(value);
					}
				}
			});
		}

		@Override
		public InputStream getContent() throws IOException {
			return status >= 400 ? connection.getErrorStream() : connection.getInputStream();
		}

		@Override
		public String getContentEncoding() {
			return connection.getContentEncoding();
		}

		@Override
		public long getContentLength() {
			return connection.getContentLengthLong();
		}

		@Override
		public String getContentType() {
			return connection.getContentType();
		}

		@Override
		public String getStatusLine() {
			return connection.getHeaderField(0);
		}

		@Override
		public int getStatusCode() {
			return status;
		}

		@Override
		public String getReasonPhrase() throws IOException {
			return connection.getResponseMessage();
		}

		@Override
		public int getHeaderCount() {
			return headerNames.size();
		}

		@Override
		public String getHeaderName(int index) {
			return headerNames.get(index);
		}

		@Override
		public String getHeaderValue(int index) {
			return headerValues.get(index);
		}

		@Override
		public void disconnect() {
			connection.disconnect();
		}
	}
}
