package com.animeartshop.model;

import jakarta.persistence.*;

import java.time.Instant;

/** One original character design, sold as a character pack (+ optional editable PSD add-on). */
@Entity
@Table(name = "designs")
public class Design {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true) private String slug;
    @Column(nullable = false) private String title;
    @Column(nullable = false, columnDefinition = "text") private String description = "";
    /** Character pack price in pesos (database column kept from v1: price_personal). */
    @Column(name = "price_personal", nullable = false) private int price;
    /** Editable PSD add-on price in pesos, null = add-on not offered. */
    @Column(name = "price_psd") private Integer pricePsd;
    @Column(name = "preview_file", nullable = false) private String previewFile;
    @Column(nullable = false) private boolean active = true;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();

    // ---- character profile (shown on the design page) ----
    @Column(name = "character_name") private String characterName;
    @Column(name = "character_role") private String characterRole;
    @Column(name = "character_personality") private String characterPersonality;
    @Column(name = "character_story", columnDefinition = "text") private String characterStory;

    public Long getId() { return id; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getPrice() { return price; }
    public void setPrice(int price) { this.price = price; }
    public Integer getPricePsd() { return pricePsd; }
    public void setPricePsd(Integer pricePsd) { this.pricePsd = pricePsd; }
    public String getPreviewFile() { return previewFile; }
    public void setPreviewFile(String previewFile) { this.previewFile = previewFile; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public String getCharacterName() { return characterName; }
    public void setCharacterName(String characterName) { this.characterName = characterName; }
    public String getCharacterRole() { return characterRole; }
    public void setCharacterRole(String characterRole) { this.characterRole = characterRole; }
    public String getCharacterPersonality() { return characterPersonality; }
    public void setCharacterPersonality(String characterPersonality) { this.characterPersonality = characterPersonality; }
    public String getCharacterStory() { return characterStory; }
    public void setCharacterStory(String characterStory) { this.characterStory = characterStory; }
}
