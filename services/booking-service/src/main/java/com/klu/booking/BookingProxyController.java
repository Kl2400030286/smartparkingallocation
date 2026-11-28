package com.klu.booking;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.ResourceAccessException;

import java.util.Collections;
import java.util.Set;

@RestController
@RequestMapping("/api/bookings")
public class BookingProxyController {
	private final RestTemplate http;
	private final String parkingUrl;
	private final String billingUrl;

	@Autowired
	public BookingProxyController(@Value("${parkgrid.parking-url:http://localhost:8080}") String parkingUrl,
			@Value("${parkgrid.billing-url:http://localhost:8083}") String billingUrl) {
		this(new RestTemplate(), parkingUrl, billingUrl);
	}

	BookingProxyController(RestTemplate http, String parkingUrl, String billingUrl) {
		this.http = http;
		this.parkingUrl = parkingUrl;
		this.billingUrl = billingUrl;
	}

	@RequestMapping(value = { "", "/", "/mine", "/{id}/cancel" }, method = { RequestMethod.GET, RequestMethod.POST })
	public ResponseEntity<String> forward(HttpServletRequest request, @RequestBody(required = false) String body) {
		return exchange(parkingUrl + request.getRequestURI(), request, body);
	}

	@GetMapping("/{id}/quote")
	public ResponseEntity<String> quote(@PathVariable long id, HttpServletRequest request) {
		return exchange(billingUrl + "/internal/billing/bookings/" + id + "/quote", request, null);
	}

	private ResponseEntity<String> exchange(String url, HttpServletRequest request, String body) {
		HttpHeaders headers = new HttpHeaders();
		Set<String> hopByHopHeaders = Set.of(
				"connection",
				"content-length",
				"host",
				"keep-alive",
				"proxy-authenticate",
				"proxy-authorization",
				"te",
				"trailer",
				"transfer-encoding",
				"upgrade");
		Collections.list(request.getHeaderNames()).forEach(name -> {
			if (!hopByHopHeaders.contains(name.toLowerCase())) {
				headers.add(name, request.getHeader(name));
			}
		});
		HttpEntity<String> entity = new HttpEntity<>(body, headers);
		try {
			return http.exchange(url, HttpMethod.valueOf(request.getMethod()), entity, String.class);
		} catch (org.springframework.web.client.HttpStatusCodeException ex) {
			return ResponseEntity.status(ex.getStatusCode()).headers(responseHeaders(ex.getResponseHeaders()))
					.body(ex.getResponseBodyAsString());
		} catch (ResourceAccessException ex) {
			return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
					.body("{\"error\":\"Parking service is unavailable\"}");
		}
	}

	private HttpHeaders responseHeaders(HttpHeaders source) {
		HttpHeaders headers = new HttpHeaders();
		Set<String> hopByHopHeaders = Set.of(
				"connection",
				"content-length",
				"keep-alive",
				"proxy-authenticate",
				"proxy-authorization",
				"te",
				"trailer",
				"transfer-encoding",
				"upgrade");
		source.forEach((name, values) -> {
			if (!hopByHopHeaders.contains(name.toLowerCase())) {
				headers.put(name, values);
			}
		});
		return headers;
	}
}
