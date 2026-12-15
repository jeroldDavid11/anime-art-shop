package com.animeartshop.repository;

import com.animeartshop.model.DesignFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface DesignFileRepository extends JpaRepository<DesignFile, Long> {
    List<DesignFile> findByDesignIdOrderByIdAsc(Long designId);
    List<DesignFile> findByDesignIdAndTierOrderByIdAsc(Long designId, String tier);
    List<DesignFile> findByDesignIdIn(Collection<Long> designIds);
    long countByDesignId(Long designId);
}
