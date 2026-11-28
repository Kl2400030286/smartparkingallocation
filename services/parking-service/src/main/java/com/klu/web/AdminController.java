package com.klu.web;

import com.klu.repo.BookingRepository;
import com.klu.service.AuthService;
import com.klu.service.ParkingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
	private final BookingRepository bookings;
	private final AuthService auth;
	private final ParkingService parking;

	public AdminController(BookingRepository b, AuthService a, ParkingService p) {
		bookings = b;
		auth = a;
		parking = p;
	}

	public record AdminRegistration(@Email @NotBlank String email, @Size(min = 8) String password) {
	}

	public record SlotStatusRequest(com.klu.domain.ParkingSlot.Status status) {
	}

	@PostMapping("/admins")
	public Map<String, Object> createAdmin(@Valid @RequestBody AdminRegistration r) {
		return auth.createAdmin(r.email(), r.password());
	}

	@PostMapping("/slots/{id}/revoke")
	public Map<String, Object> revokeSlot(@PathVariable Long id) {
		return parking.revokeSlot(id);
	}

	@PatchMapping("/slots/{id}/status")
	public Map<String, Object> updateSlotStatus(@PathVariable Long id, @RequestBody SlotStatusRequest r) {
		return parking.updateSlotStatus(id, r.status());
	}

	@GetMapping("/metrics")
	public Map<String, Object> metrics() {
		var all = bookings.findAll();
		long revenue = all.stream().mapToLong(b -> b.getAmountCents()).sum();
		return Map.of("totalBookings", all.size(), "confirmedBookings",
				all.stream().filter(b -> b.getStatus().name().equals("CONFIRMED")).count(), "revenueCents", revenue,
				"revenueInr", revenue, "currency", "INR");
	}
}
