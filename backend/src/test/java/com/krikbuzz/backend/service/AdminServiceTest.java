package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.backend.dto.AdminOverviewResponse;
import com.krikbuzz.backend.dto.RegisterResponse;
import com.krikbuzz.backend.exception.ResourceConflictException;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

/**
 * Unit tests for {@link AdminService}.
 */
@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

	@Mock
	private MatchRepository matchRepository;

	@Mock
	private UserRepository userRepository;

	@InjectMocks
	private AdminService adminService;

	@Test
	void getOverviewReturnsAggregatedMatchAndUserCounts() {
		Match recent = new Match("India", "Australia", "Wankhede", MatchType.T20);
		recent.setId("m-1");

		when(matchRepository.count()).thenReturn(10L);
		when(matchRepository.countByStatus(MatchStatus.LIVE)).thenReturn(2L);
		when(matchRepository.countByStatus(MatchStatus.UPCOMING)).thenReturn(4L);
		when(matchRepository.countByStatus(MatchStatus.COMPLETED)).thenReturn(3L);
		when(matchRepository.countByStatus(MatchStatus.CANCELLED)).thenReturn(1L);
		when(userRepository.count()).thenReturn(15L);
		when(matchRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(recent)));

		AdminOverviewResponse overview = adminService.getOverview();

		assertEquals(10L, overview.totalMatches());
		assertEquals(2L, overview.liveMatches());
		assertEquals(4L, overview.upcomingMatches());
		assertEquals(3L, overview.completedMatches());
		assertEquals(1L, overview.cancelledMatches());
		assertEquals(15L, overview.totalUsers());
		assertEquals(1, overview.recentMatches().size());
	}

	@Test
	void updateUserRolePreventsDemotingLastAdminAccount() {
		User soleAdmin = new User("sole_admin", "admin@krikbuzz.local", "$2a$10$hash", UserRole.ADMIN);
		soleAdmin.setId("u-admin");

		when(userRepository.findById("u-admin")).thenReturn(Optional.of(soleAdmin));
		when(userRepository.countByRole(UserRole.ADMIN)).thenReturn(1L);

		assertThrows(ResourceConflictException.class,
				() -> adminService.updateUserRole("u-admin", UserRole.FAN));
		verify(userRepository, never()).save(any());
	}

	@Test
	void updateUserRoleAllowsDemotionWhenAnotherAdminExists() {
		User admin = new User("admin_two", "admin2@krikbuzz.local", "$2a$10$hash", UserRole.ADMIN);
		admin.setId("u-admin-2");

		when(userRepository.findById("u-admin-2")).thenReturn(Optional.of(admin));
		when(userRepository.countByRole(UserRole.ADMIN)).thenReturn(2L);
		when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

		RegisterResponse updated = adminService.updateUserRole("u-admin-2", UserRole.FAN);

		assertEquals(UserRole.FAN, updated.role());
	}

	@Test
	void updateUserRolePreventsDemotingPrimaryAdminEvenWhenOtherAdminsExist() {
		User primaryAdmin = new User("primary_admin", "primary@krikbuzz.local", "$2a$10$hash", UserRole.ADMIN);
		primaryAdmin.setId("u-admin-1");

		when(userRepository.findById("u-admin-1")).thenReturn(Optional.of(primaryAdmin));
		when(userRepository.countByRole(UserRole.ADMIN)).thenReturn(3L);
		when(userRepository.findFirstByRoleOrderByCreatedAtAsc(UserRole.ADMIN))
				.thenReturn(Optional.of(primaryAdmin));

		assertThrows(ResourceConflictException.class,
				() -> adminService.updateUserRole("u-admin-1", UserRole.FAN));
		verify(userRepository, never()).save(any());
	}
}
