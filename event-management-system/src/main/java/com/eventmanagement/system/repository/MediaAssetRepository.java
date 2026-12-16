package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.MediaAsset;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MediaAssetRepository extends JpaRepository<MediaAsset, Long> {
    List<MediaAsset> findTop100ByOwnerEmailOrderByCreatedAtDesc(String ownerEmail);
}
