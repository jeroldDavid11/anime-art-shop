package com.animeartshop.repository;

import com.animeartshop.model.Design;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DesignRepository extends JpaRepository<Design, Long> {
    List<Design> findByActiveTrueOrderByCreatedAtDescIdDesc();
    List<Design> findAllByOrderByCreatedAtDescIdDesc();
    Optional<Design> findBySlug(String slug);
    Optional<Design> findBySlugAndActiveTrue(String slug);
    boolean existsBySlug(String slug);
    List<Design> findBySlugStartingWith(String prefix);
}
