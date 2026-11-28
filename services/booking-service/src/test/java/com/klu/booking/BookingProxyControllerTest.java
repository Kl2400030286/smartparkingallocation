package com.klu.booking;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BookingProxyControllerTest {
	private RestTemplate http;
	private MockRestServiceServer server;
	private BookingProxyController controller;

	@BeforeEach
	void setUp() {
		http = new RestTemplate();
		server = MockRestServiceServer.createServer(http);
		controller = new BookingProxyController(http, "http://parking.test", "http://billing.test");
	}

	@AfterEach
	void verifyRequests() {
		server.verify();
	}

	@Test
	void forwardsBookingRequestAndPreservesApplicationHeadersOnly() {
		server.expect(requestTo("http://parking.test/api/bookings"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header("Authorization", "Bearer user-token"))
				.andExpect(headerDoesNotExist("Connection"))
				.andExpect(content().string("{\"slotId\":12}"))
				.andRespond(withStatus(HttpStatus.CONFLICT)
						.body("{\"error\":\"slot unavailable\"}")
						.header("X-Downstream", "parking")
						.header("Transfer-Encoding", "chunked"));
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/bookings");
		request.addHeader("Authorization", "Bearer user-token");
		request.addHeader("Connection", "keep-alive");

		var response = controller.forward(request, "{\"slotId\":12}");

		assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
		assertEquals("{\"error\":\"slot unavailable\"}", response.getBody());
		assertEquals("parking", response.getHeaders().getFirst("X-Downstream"));
		assertEquals(null, response.getHeaders().getFirst("Transfer-Encoding"));
	}

	@Test
	void quoteRoutesToBillingService() {
		server.expect(requestTo("http://billing.test/internal/billing/bookings/42/quote"))
				.andExpect(method(HttpMethod.GET))
				.andExpect(header("Authorization", "Bearer user-token"))
				.andRespond(withSuccess("{\"bookingId\":42}", org.springframework.http.MediaType.APPLICATION_JSON));
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/bookings/42/quote");
		request.addHeader("Authorization", "Bearer user-token");

		var response = controller.quote(42L, request);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals("{\"bookingId\":42}", response.getBody());
	}

	@Test
	void unavailableParkingServiceReturnsServiceUnavailable() {
		server.expect(requestTo("http://parking.test/api/bookings/mine"))
				.andExpect(method(HttpMethod.GET))
				.andRespond(request -> {
					throw new ResourceAccessException("connection refused");
				});
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/bookings/mine");

		var response = controller.forward(request, null);

		assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
		assertEquals("{\"error\":\"Parking service is unavailable\"}", response.getBody());
	}

	@Test
	void forwardsUnauthorizedResponseFromParkingService() {
		server.expect(requestTo("http://parking.test/api/bookings/mine"))
				.andExpect(method(HttpMethod.GET))
				.andRespond(withStatus(HttpStatus.UNAUTHORIZED)
						.body("{\"error\":\"Authentication required\"}"));
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/bookings/mine");
		request.addHeader("Authorization", "Bearer expired-token");

		var response = controller.forward(request, null);

		assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
		assertEquals("{\"error\":\"Authentication required\"}", response.getBody());
	}
}
