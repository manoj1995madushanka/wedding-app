package com.weddingapp;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Keeps cookies between calls, and sends the CSRF token as the frontend does. Each one is another device. */
public class TestBrowser {

	private final RestTestClient client;
	private final Map<String, ResponseCookie> cookies = new LinkedHashMap<>();

	public TestBrowser(RestTestClient client) {
		this.client = client;
	}

	/** @param json is empty when the answer has no content */
	public record Answer(int status, JsonNode json) {

		public String code() {
			return json.path("code").asString();
		}
	}

	public Answer get(String uri) {
		return keepCookies(client.get().uri(uri).cookies(all -> cookies.forEach((name, cookie) -> all.add(name, cookie.getValue())))
			.exchange());
	}

	public Answer post(String uri, String json) {
		Answer answer = postOnce(uri, json);
		return answer.code().equals("CSRF_INVALID") ? postOnce(uri, json) : answer;
	}

	public ResponseCookie cookie(String name) {
		return cookies.get(name);
	}

	public void setCookie(ResponseCookie cookie) {
		cookies.put(cookie.getName(), cookie);
	}

	private Answer postOnce(String uri, String json) {
		ResponseCookie token = cookies.get("XSRF-TOKEN");
		return keepCookies(client.post().uri(uri)
			.cookies(all -> cookies.forEach((name, cookie) -> all.add(name, cookie.getValue())))
			.header("X-XSRF-TOKEN", token == null ? "none" : token.getValue())
			.contentType(MediaType.APPLICATION_JSON).body(json).exchange());
	}

	private Answer keepCookies(RestTestClient.ResponseSpec response) {
		EntityExchangeResult<byte[]> result = response.expectBody().returnResult();
		result.getResponseCookies().values().forEach(sent -> sent.forEach(cookie -> {
			if (cookie.getMaxAge().isZero()) {
				cookies.remove(cookie.getName());
			} else {
				cookies.put(cookie.getName(), cookie);
			}
		}));
		byte[] body = result.getResponseBodyContent();
		return new Answer(result.getStatus().value(),
				JsonMapper.shared().readTree(body == null || body.length == 0 ? "{}".getBytes() : body));
	}
}
