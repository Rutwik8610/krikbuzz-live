package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.AdminOverviewResponse;
import com.krikbuzz.backend.dto.RegisterResponse;
import com.krikbuzz.backend.dto.UpdateUserRoleRequest;
import com.krikbuzz.backend.service.AdminService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative REST endpoints for dashboard metrics and user role management.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

	private final AdminService adminService;

	public AdminController(AdminService adminService) {
		this.adminService = adminService;
	}

	@GetMapping("/overview")
	public ResponseEntity<AdminOverviewResponse> getOverview() {
		return ResponseEntity.ok(adminService.getOverview());
	}

	@GetMapping("/users")
	public ResponseEntity<List<RegisterResponse>> getUsers() {
		return ResponseEntity.ok(adminService.getAllUsers());
	}

	@PatchMapping("/users/{id}/role")
	public ResponseEntity<RegisterResponse> updateUserRole(
			@PathVariable String id,
			@Valid @RequestBody UpdateUserRoleRequest request) {
		return ResponseEntity.ok(adminService.updateUserRole(id, request.role()));
	}
}
