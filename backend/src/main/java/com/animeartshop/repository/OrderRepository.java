package com.animeartshop.repository;

import com.animeartshop.model.ShopOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<ShopOrder, Long> {
    Optional<ShopOrder> findByRef(String ref);
    Optional<ShopOrder> findByCheckoutId(String checkoutId);
    Optional<ShopOrder> findByDownloadTokenAndStatus(String token, String status);
    boolean existsByDesignId(Long designId);
    List<ShopOrder> findByDesignId(Long designId);

    @Query("select o from ShopOrder o where o.ref = :ref and lower(o.email) = lower(:email)")
    Optional<ShopOrder> findByRefAndEmail(@Param("ref") String ref, @Param("email") String email);

    @Query("select o from ShopOrder o where lower(o.email) = lower(:email) and o.status = 'paid' order by o.id desc")
    List<ShopOrder> findPaidByEmail(@Param("email") String email);

    /** Marks an order paid only if it is still pending. Returns 1 if this call changed it, 0 if it was already paid. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
           update ShopOrder o set o.status = 'paid', o.paidAt = :now, o.downloadToken = :token, o.tokenExpires = :expires
           where o.id = :id and o.status = 'pending'""")
    int markPaidIfPending(@Param("id") Long id, @Param("token") String token,
                          @Param("expires") Instant expires, @Param("now") Instant now);

    @Modifying
    @Query("update ShopOrder o set o.downloads = o.downloads + 1 where o.id = :id")
    void incrementDownloads(@Param("id") Long id);
}
