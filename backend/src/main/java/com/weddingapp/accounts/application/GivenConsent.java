package com.weddingapp.accounts.application;

import com.weddingapp.accounts.domain.ConsentPurpose;
import java.util.Locale;

/**
 * A box that a person ticked.
 *
 * @param textVersion the number of the text beside the box
 * @param language of that text
 */
public record GivenConsent(ConsentPurpose purpose, int textVersion, Locale language) {
}
