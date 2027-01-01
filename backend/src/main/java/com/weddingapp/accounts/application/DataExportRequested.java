package com.weddingapp.accounts.application;

import com.weddingapp.shared.AccountId;
import java.util.UUID;

/** Somebody waits for a ZIP with their data. Only for this module. */
record DataExportRequested(AccountId account, UUID export) {
}
