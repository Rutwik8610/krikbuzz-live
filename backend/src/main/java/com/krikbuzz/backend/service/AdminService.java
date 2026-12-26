package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.AdminOverviewResponse;
import com.krikbuzz.backend.dto.MatchResponse;
import com.krikbuzz.backend.dto.RegisterResponse;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.exception.ResourceConflictException;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.UserRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Administrative service for dashboard overview metrics and user role management.
 */
@Service
public class AdminService {

	private final MatchRepository matchRepository;
	private final UserRepository userRepository;

	public AdminService(MatchRepository matchRepository, UserRepository userRepository) {
		this.matchRepository = matchRepository;
		this.userRepository = userRepository;
	}

	public AdminOverviewResponse getOverview() {
		long totalMatches = matchRepository.count();
		long liveMatches = matchRepository.countByStatus(MatchStatus.LIVE);
		long upcomingMatches = matchRepository.countByStatus(MatchStatus.UPCOMING);
		long completedMatches = matchRepository.countByStatus(MatchStatus.COMPLETED);
		long cancelledMatches = matchRepository.countByStatus(MatchStatus.CANCELLED);
		long totalUsers = userRepository.count();

		List<MatchResponse> recentMatches = matchRepository
				.findAll(PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt")))
				.getContent()
				.stream()
				.map(MatchResponse::from)
				.toList();

		return new AdminOverviewResponse(
				totalMatches,
				liveMatches,
				upcomingMatches,
				completedMatches,
				cancelledMatches,
				totalUsers,
				recentMatches);
	}

	public List<RegisterResponse> getAllUsers() {
		return userRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))
				.stream()
				.map(RegisterResponse::from)
				.toList();
	}

	public RegisterResponse updateUserRole(String userId, UserRole newRole) {
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new MatchNotFoundException("User not found with id: " + userId));

		if (user.getRole() == UserRole.ADMIN && newRole != UserRole.ADMIN) {
			long adminCount = userRepository.countByRole(UserRole.ADMIN);
			if (adminCount <= 1) {
				throw new ResourceConflictException("Cannot remove the last ADMIN account");
			}
			boolean isPrimaryAdmin = userRepository
					.findFirstByRoleOrderByCreatedAtAsc(UserRole.ADMIN)
					.map(primary -> primary.getId().equals(user.getId()))
					.orElse(false);
			if (isPrimaryAdmin) {
				throw new ResourceConflictException("Cannot demote the primary ADMIN account");
			}
		}

		user.setRole(newRole);
		User saved = userRepository.save(user);
		return RegisterResponse.from(saved);
	}
}
