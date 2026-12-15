package com.animeartshop.service;

import com.animeartshop.model.Design;
import com.animeartshop.model.ShopOrder;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * LICENSE.txt included in every download. One personal-use license for everyone;
 * business / merch use only with the artist's written permission.
 * Edit the wording here; have a lawyer review it before launch.
 */
public final class LicenseText {
    private LicenseText() {}

    public static String build(Design design, ShopOrder order, String artist, String contactEmail, ZoneId zone) {
        String character = design.getCharacterName() == null ? "" : "Character: " + design.getCharacterName() + "\n";
        String contact = contactEmail == null || contactEmail.isBlank()
            ? "contact the artist through the shop" : "email " + contactEmail;
        return """
            PERSONAL USE LICENSE
            Artwork: "%s"
            %sOriginal character and artwork by: %s
            Order: %s   Buyer: %s   Date: %s
            Included: %s

            This is an original character. This purchase gives you a personal
            license (permission to use the files), not ownership of the character.

            YOU MAY
            - Use the files as wallpapers, profile pictures and stickers for yourself.
            - Print the artwork on items for yourself, or as an unpaid gift
              (e.g. your own t-shirt, phone case, poster).
            %s
            YOU MAY NOT
            - Sell anything that uses this character or artwork (shirts, stickers,
              prints, keychains, etc.), or use it for a business or brand.
            - Share, repost, upload or give away the files.
            - Claim that you created the character or the artwork.
            - Turn it into NFTs.

            Want to use this character for merch, a business, a stream or another
            project? Ask first: %s. Permission is given case by case, in writing.
            """.formatted(design.getTitle(), character, artist, order.getRef(), order.getEmail(), LocalDate.now(zone),
                          order.isWithPsd() ? "Character pack + editable PSD" : "Character pack",
                          order.isWithPsd()
                              ? "- Edit the PSD (colors, layers, background) for your own personal use.\n"
                              : "",
                          contact);
    }
}
