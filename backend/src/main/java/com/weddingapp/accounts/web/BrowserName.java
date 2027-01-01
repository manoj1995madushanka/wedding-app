package com.weddingapp.accounts.web;

import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Names the browser and system, so that people recognise their devices in the list. A guess, which must decide nothing:
 * browsers may say what they like. An iPad often says it is a Mac.
 */
record BrowserName(@Nullable String browser, @Nullable String system) {

	/** In this order, because most browsers also claim to be Chrome or Safari. */
	private static final Map<String, String> BROWSERS = inOrder("Edg", "Edge", "OPR/", "Opera", "SamsungBrowser/",
			"Samsung Internet", "Firefox/", "Firefox", "FxiOS/", "Firefox", "Chrome/", "Chrome", "CriOS/", "Chrome", "Safari/",
			"Safari");

	/** In this order, because Android also claims to be Linux, and an iPhone to be like a Mac. */
	private static final Map<String, String> SYSTEMS = inOrder("Android", "Android", "iPhone", "iPhone", "iPad", "iPad",
			"Windows", "Windows", "Macintosh", "Mac", "CrOS", "ChromeOS", "Linux", "Linux");

	/** @param userAgent the header that every browser sends */
	static BrowserName of(@Nullable String userAgent) {
		return new BrowserName(find(BROWSERS, userAgent), find(SYSTEMS, userAgent));
	}

	private static @Nullable String find(Map<String, String> names, @Nullable String userAgent) {
		return userAgent == null ? null : names.entrySet().stream().filter(name -> userAgent.contains(name.getKey()))
			.map(Map.Entry::getValue).findFirst().orElse(null);
	}

	private static Map<String, String> inOrder(String... signsAndNames) {
		Map<String, String> names = new LinkedHashMap<>();
		for (int i = 0; i < signsAndNames.length; i += 2) {
			names.put(signsAndNames[i], signsAndNames[i + 1]);
		}
		return names;
	}
}
