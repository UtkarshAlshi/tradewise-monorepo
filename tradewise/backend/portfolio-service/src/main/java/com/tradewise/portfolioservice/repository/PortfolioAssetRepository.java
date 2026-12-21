package com.tradewise.portfolioservice.repository;

import com.tradewise.portfolioservice.model.PortfolioAsset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

import java.util.UUID;

@Repository
public interface PortfolioAssetRepository extends JpaRepository<PortfolioAsset, UUID> {
    List<PortfolioAsset> findAllByPortfolioIdOrderByPurchaseDateDesc(UUID portfolioId);

    List<PortfolioAsset> findAllByPortfolioUserEmailOrderByPurchaseDateDesc(String userEmail);
}