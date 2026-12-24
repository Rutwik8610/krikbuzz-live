package com.krikbuzz.backend.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * MongoDB document representing a Krikbuzz Live user account.
 *
 * <p>The {@code password} field must store only a cryptographic hash (for example, BCrypt),
 * never a plain-text password.
 */
@Document(collection = "users")
public class User {

	@Id
	private String id;

	@NotBlank(message = "Username is required")
	@Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
	private String username;

	@NotBlank(message = "Email is required")
	@Email(message = "Email must be valid")
	@Indexed(unique = true)
	private String email;

	@NotBlank(message = "Password hash is required")
	private String password;

	@NotNull(message = "Role is required")
	private UserRole role;

	@NotNull(message = "Created timestamp is required")
	private Instant createdAt;

	private int predictionPoints;

	private int correctPredictions;

	private int totalPredictions;

	public User() {
		this.role = UserRole.FAN;
		this.createdAt = Instant.now();
		this.predictionPoints = 0;
		this.correctPredictions = 0;
		this.totalPredictions = 0;
	}

	/**
	 * Creates a new {@link User} with normalized email and default {@link UserRole#FAN} when role is null.
	 *
	 * @param username display/login username
	 * @param email user email address
	 * @param password hashed password (never plain text)
	 * @param role assigned {@link UserRole}
	 */
	public User(String username, String email, String password, UserRole role) {
		this.username = username == null ? null : username.trim();
		this.email = normalizeEmail(email);
		this.password = password;
		this.role = role == null ? UserRole.FAN : role;
		this.createdAt = Instant.now();
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username == null ? null : username.trim();
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = normalizeEmail(email);
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

	public UserRole getRole() {
		return role;
	}

	public void setRole(UserRole role) {
		this.role = role;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public int getPredictionPoints() {
		return predictionPoints;
	}

	public void setPredictionPoints(int predictionPoints) {
		this.predictionPoints = Math.max(0, predictionPoints);
	}

	public int getCorrectPredictions() {
		return correctPredictions;
	}

	public void setCorrectPredictions(int correctPredictions) {
		this.correctPredictions = Math.max(0, correctPredictions);
	}

	public int getTotalPredictions() {
		return totalPredictions;
	}

	public void setTotalPredictions(int totalPredictions) {
		this.totalPredictions = Math.max(0, totalPredictions);
	}

	private static String normalizeEmail(String email) {
		return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof User other)) {
			return false;
		}
		return Objects.equals(id, other.id) && Objects.equals(email, other.email);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id, email);
	}

	@Override
	public String toString() {
		return "User{"
				+ "id='" + id + '\''
				+ ", username='" + username + '\''
				+ ", email='" + email + '\''
				+ ", role=" + role
				+ ", createdAt=" + createdAt
				+ '}';
	}
}
