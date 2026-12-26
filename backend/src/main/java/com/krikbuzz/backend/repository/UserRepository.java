package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Spring Data MongoDB repository for {@link User} documents.
 */
public interface UserRepository extends MongoRepository<User, String> {

	/**
	 * Finds a user by their unique email address.
	 *
	 * @param email normalized email address
	 * @return matching user if present
	 */
	Optional<User> findByEmail(String email);

	/**
	 * Checks whether a user with the given email address already exists.
	 *
	 * @param email normalized email address
	 * @return {@code true} if a matching user exists, {@code false} otherwise
	 */
	boolean existsByEmail(String email);

	/**
	 * Counts users assigned to a specific {@link UserRole}.
	 *
	 * @param role authorization role
	 * @return user count
	 */
	long countByRole(UserRole role);

	/**
	 * Returns paginated users for a role ordered for leaderboard ranking.
	 */
	Page<User> findByRoleOrderByPredictionPointsDescCorrectPredictionsDescUsernameAsc(
			UserRole role, Pageable pageable);

	/**
	 * Finds the earliest registered user holding the given role (used to identify the primary ADMIN).
	 */
	Optional<User> findFirstByRoleOrderByCreatedAtAsc(UserRole role);
}
