package com.weddingapp.notification.application;

import com.weddingapp.notification.domain.NotificationId;

/** A message is ready to go out. Holds only the id, because events are saved. Only for this module. */
record NotificationSaved(NotificationId id) {
}
