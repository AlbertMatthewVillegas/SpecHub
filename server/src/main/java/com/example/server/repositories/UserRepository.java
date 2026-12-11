package com.example.server.repositories;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

import com.example.server.entities.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {
	Optional<User> findByEmail(String email);
	Optional<User> findByEmailIgnoreCase(String email);
	Optional<User> findByGoogleSubjectId(String googleSubjectId);

	@Query("""
			select user from User user
			where user.isActive = true
				and user.id <> :excludedUserId
				and (lower(user.email) like lower(concat('%', :query, '%'))
					or lower(user.displayName) like lower(concat('%', :query, '%')))
			order by user.email
			""")
	List<User> searchActiveUsers(
			@Param("query") String query,
			@Param("excludedUserId") UUID excludedUserId,
			Pageable pageable);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select user from User user where user.id = :id")
	Optional<User> findByIdForUpdate(@Param("id") UUID id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select user from User user where user.email = :email")
	Optional<User> findByEmailForUpdate(@Param("email") String email);
}
