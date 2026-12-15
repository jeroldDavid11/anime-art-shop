package com.animeartshop.model;

/**
 * Which pack a file belongs to (stored in design_files.tier).
 *  - PERSONAL ("personal"): the character pack every buyer gets
 *  - PSD ("psd"):           the editable Photoshop add-on, only for buyers who paid for it
 * Everyone gets the same personal-use license. Business / merch use is by request (contact the artist).
 */
public final class Tier {
    public static final String PERSONAL = "personal";
    public static final String PSD = "psd";

    private Tier() {}

    public static String normalizeFileTier(String tier) { return PSD.equals(tier) ? PSD : PERSONAL; }

    /** What the buyer bought, for emails, payment pages and reports. */
    public static String packLabel(boolean withPsd) { return withPsd ? "Character pack + PSD" : "Character pack"; }
}
