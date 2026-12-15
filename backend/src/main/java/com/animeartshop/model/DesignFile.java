package com.animeartshop.model;

import jakarta.persistence.*;

/** One file inside a design's pack (stored privately, only downloadable after payment). */
@Entity
@Table(name = "design_files")
public class DesignFile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "design_id", nullable = false) private Long designId;
    @Column(nullable = false) private String label;
    @Column(nullable = false) private String tier = Tier.PERSONAL;
    @Column(name = "stored_name", nullable = false) private String storedName;
    @Column(name = "original_name", nullable = false) private String originalName;
    @Column(name = "size_bytes", nullable = false) private long sizeBytes;

    public DesignFile() {}
    public DesignFile(Long designId, String label, String tier, String storedName, String originalName, long sizeBytes) {
        this.designId = designId; this.label = label; this.tier = tier;
        this.storedName = storedName; this.originalName = originalName; this.sizeBytes = sizeBytes;
    }

    public Long getId() { return id; }
    public Long getDesignId() { return designId; }
    public String getLabel() { return label; }
    public String getTier() { return tier; }
    public String getStoredName() { return storedName; }
    public String getOriginalName() { return originalName; }
    public long getSizeBytes() { return sizeBytes; }
}
