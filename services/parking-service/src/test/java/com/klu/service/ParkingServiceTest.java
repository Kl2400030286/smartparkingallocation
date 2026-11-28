package com.klu.service;

import com.klu.domain.Booking;
import com.klu.domain.ParkingSlot;
import com.klu.domain.ParkingZone;
import com.klu.repo.BookingRepository;
import com.klu.repo.ParkingSlotRepository;
import com.klu.repo.ParkingZoneRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ParkingServiceTest {
	@Mock
	ParkingZoneRepository zones;
	@Mock
	ParkingSlotRepository slots;
	@Mock
	BookingRepository bookings;
	@InjectMocks
	ParkingService parking;

	@Test
	void createZonePersistsTheZoneAndEverySlot() {
		when(zones.save(any(ParkingZone.class))).thenAnswer(invocation -> invocation.getArgument(0));

		ParkingZone zone = parking.createZone("Downtown", "1 Main Street", 3, 25);

		assertEquals("Downtown", zone.getName());
		assertEquals(3, zone.getCapacity());
		assertEquals(25, zone.getRateCents());
		verify(zones).save(any(ParkingZone.class));
		verify(slots, times(3)).save(any(ParkingSlot.class));
		verify(slots).save(argThat(slot -> slot.getSlotNumber().equals("S-1")));
		verify(slots).save(argThat(slot -> slot.getSlotNumber().equals("S-3")));
	}

	@Test
	void availabilityReturnsCountsBySlotStatus() {
		ParkingZone zone = new ParkingZone("Downtown", "1 Main Street", 5, 25);
		when(zones.findById(7L)).thenReturn(Optional.of(zone));
		when(slots.countByZoneIdAndStatus(7L, ParkingSlot.Status.AVAILABLE)).thenReturn(2L);
		when(slots.countByZoneIdAndStatus(7L, ParkingSlot.Status.RESERVED)).thenReturn(1L);
		when(slots.countByZoneIdAndStatus(7L, ParkingSlot.Status.OCCUPIED)).thenReturn(1L);
		when(slots.countByZoneIdAndStatus(7L, ParkingSlot.Status.MAINTENANCE)).thenReturn(1L);

		var availability = parking.availability(7L);

		assertEquals(7L, availability.get("zoneId"));
		assertEquals(5, availability.get("capacity"));
		assertEquals(2L, availability.get("available"));
		assertEquals(1L, availability.get("reserved"));
		assertEquals(1L, availability.get("occupied"));
		assertEquals(1L, availability.get("maintenance"));
	}

	@Test
	void statusUpdateRejectsReservedBecauseBookingsOwnThatTransition() {
		when(slots.findByIdForUpdate(12L))
				.thenReturn(Optional.of(new ParkingSlot(new ParkingZone("Downtown", "1 Main Street", 2, 25), "S-1")));

		var exception = assertThrows(IllegalArgumentException.class,
				() -> parking.updateSlotStatus(12L, ParkingSlot.Status.RESERVED));

		assertEquals("RESERVED is assigned by the booking flow", exception.getMessage());
		verify(slots).findByIdForUpdate(12L);
		verifyNoInteractions(bookings);
	}

	@Test
	void statusUpdateChangesSlotToOccupied() {
		ParkingSlot slot = new ParkingSlot(new ParkingZone("Downtown", "1 Main Street", 2, 25), "S-1");
		when(slots.findByIdForUpdate(12L)).thenReturn(Optional.of(slot));

		var result = parking.updateSlotStatus(12L, ParkingSlot.Status.OCCUPIED);

		assertEquals(ParkingSlot.Status.OCCUPIED, slot.getStatus());
		assertEquals(12L, result.get("slotId"));
		assertEquals(ParkingSlot.Status.OCCUPIED, result.get("status"));
		verify(slots).findByIdForUpdate(12L);
	}

	@Test
	void revokingSlotCancelsConfirmedBookingsAndMovesItToMaintenance() {
		ParkingSlot slot = new ParkingSlot(new ParkingZone("Downtown", "1 Main Street", 2, 25), "S-1");
		Booking first = mock(Booking.class);
		Booking second = mock(Booking.class);
		when(slots.findByIdForUpdate(12L)).thenReturn(Optional.of(slot));
		when(bookings.findBySlotIdAndStatus(12L, Booking.Status.CONFIRMED)).thenReturn(List.of(first, second));

		var result = parking.revokeSlot(12L);

		assertEquals(ParkingSlot.Status.MAINTENANCE, slot.getStatus());
		assertEquals(ParkingSlot.Status.MAINTENANCE, result.get("status"));
		assertEquals(2, result.get("revokedBookings"));
		verify(first).setStatus(Booking.Status.CANCELLED);
		verify(second).setStatus(Booking.Status.CANCELLED);
	}
}
