package com.weddingapp.notification.domain;

import com.weddingapp.notification.Template;
import java.time.Instant;
import java.util.Map;

/** A message as the app shows it to its owner. The frontend translates the template and fills in the values. */
public record InboxMessage(NotificationId id, Template template, Map<String, String> values, Instant createdAt) {
}
