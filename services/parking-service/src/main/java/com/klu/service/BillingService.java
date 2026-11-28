package com.klu.service;

import com.klu.domain.Booking;
import com.klu.domain.ParkingSlot;
import com.klu.repo.BookingRepository;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.Map;

@Service
public class BillingService {
	private final BookingRepository bookings;

	public BillingService(BookingRepository bookings) {
		this.bookings = bookings;
	}

	public Map<String, Object> quote(ParkingSlot slot, Instant startTime, Instant endTime) {
		long hours = Math.max(1, (endTime.getEpochSecond() - startTime.getEpochSecond() + 3599) / 3600);
		long rate = slot.getZone().getRateCents();
		return Map.of("durationHours", hours, "ratePerHourCents", rate, "totalCents", hours * rate, "ratePerHourInr",
				rate, "totalInr", hours * rate, "currency", "INR");
	}

	public Map<String, Object> quote(Long id) {
		Booking booking = bookings.findById(id).orElseThrow();
		long hours = Math.max(1,
				(booking.getEndTime().getEpochSecond() - booking.getStartTime().getEpochSecond() + 3599) / 3600);
		long rate = booking.getSlot().getZone().getRateCents();
		return Map.of("bookingId", id, "durationHours", hours, "ratePerHourCents", rate, "totalCents", hours * rate,
				"ratePerHourInr", rate, "totalInr", hours * rate, "currency", "INR");
	}

	public long calculate(Booking booking) {
		long hours = Math.max(1,
				(booking.getEndTime().getEpochSecond() - booking.getStartTime().getEpochSecond() + 3599) / 3600);
		return hours * booking.getSlot().getZone().getRateCents();
	}
}
