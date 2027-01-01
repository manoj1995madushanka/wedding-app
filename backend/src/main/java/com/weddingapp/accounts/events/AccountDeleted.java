package com.weddingapp.accounts.events;

import com.weddingapp.shared.AccountId;

/**
 * An account was erased and cannot come back. Every module that saves anything about people listens to this and deletes
 * everything of this account, with its files (ACC-11). Only payment records stay, without anything from a profile.
 */
public record AccountDeleted(AccountId account) {
}
