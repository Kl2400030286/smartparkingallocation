package com.klu.billing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BillingProxyControllerTest {
	private RestTemplate http;
	private MockRestServiceServer server;
	private BillingProxyController controller;

	@BeforeEach
	void setUp() {
		http = new RestTemplate();
		server = MockRestServiceServer.createServer(http);
		controller = new BillingProxyController(http, "http://parking.test");
	}

	@AfterEach
	void verifyRequests() {
		server.verify();
	}

	@Test
	void quoteForwardsToParkingInternalBillingEndpoint() {
		server.expect(requestTo("http://parking.test/internal/billing/bookings/42/quote"))
				.andExpect(method(HttpMethod.GET))
				.andExpect(header("Authorization", "Bearer user-token"))
				.andRespond(withSuccess("{\"bookingId\":42,\"totalInr\":50}", MediaType.APPLICATION_JSON));
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/billing/bookings/42/quote");
		request.addHeader("Authorization", "Bearer user-token");

		var response = controller.quote(42L, request);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals("{\"bookingId\":42,\"totalInr\":50}", response.getBody());
	}

	@Test
	void quoteForwardsCorrelationIdToParkingService() {
		server.expect(requestTo("http://parking.test/internal/billing/bookings/43/quote"))
				.andExpect(method(HttpMethod.GET))
				.andExpect(header("X-Correlation-ID", "request-123"))
				.andRespond(withSuccess("{\"bookingId\":43,\"totalInr\":75}", MediaType.APPLICATION_JSON));
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/billing/bookings/43/quote");
		request.addHeader("X-Correlation-ID", "request-123");

		var response = controller.quote(43L, request);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals("{\"bookingId\":43,\"totalInr\":75}", response.getBody());
	}
}
