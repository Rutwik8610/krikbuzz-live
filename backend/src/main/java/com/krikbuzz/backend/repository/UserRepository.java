package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.User;
import java.util.Optional;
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
}
