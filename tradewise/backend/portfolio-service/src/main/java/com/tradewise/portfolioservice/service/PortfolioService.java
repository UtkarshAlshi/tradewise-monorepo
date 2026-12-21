package com.tradewise.portfolioservice.service;

import com.tradewise.portfolioservice.dto.AddAssetRequest;
import com.tradewise.portfolioservice.dto.CreatePortfolioRequest;
import com.tradewise.portfolioservice.dto.UpdatePortfolioRequest;
import com.tradewise.portfolioservice.dto.response.PortfolioAssetResponse;
import com.tradewise.portfolioservice.dto.response.PortfolioResponse;
import com.tradewise.portfolioservice.exception.ForbiddenException;
import com.tradewise.portfolioservice.exception.ResourceNotFoundException;
import com.tradewise.portfolioservice.model.Portfolio;
import com.tradewise.portfolioservice.model.PortfolioAsset;
import com.tradewise.portfolioservice.repository.PortfolioAssetRepository;
import com.tradewise.portfolioservice.repository.PortfolioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class PortfolioService {

    private final PortfolioRepository portfolioRepository;
    private final PortfolioAssetRepository portfolioAssetRepository;

    public PortfolioService(PortfolioRepository portfolioRepository,
                            PortfolioAssetRepository portfolioAssetRepository) {
        this.portfolioRepository = portfolioRepository;
        this.portfolioAssetRepository = portfolioAssetRepository;
    }

    @Transactional
    public PortfolioResponse createPortfolio(CreatePortfolioRequest request, String userEmail) {
        Portfolio portfolio = Portfolio.builder()
                .name(request.getName().trim())
                .description(trimToNull(request.getDescription()))
                .userEmail(userEmail)
                .build();

        return toResponse(portfolioRepository.saveAndFlush(portfolio));
    }

    @Transactional(readOnly = true)
    public List<PortfolioResponse> getPortfoliosByUser(String userEmail) {
        return portfolioRepository.findByUserEmailOrderByCreatedAtDesc(userEmail).stream()
                .map(PortfolioService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PortfolioResponse getPortfolio(UUID portfolioId, String userEmail) {
        return toResponse(findOwnedPortfolio(portfolioId, userEmail));
    }

    @Transactional
    public PortfolioResponse updatePortfolio(UUID portfolioId, UpdatePortfolioRequest request, String userEmail) {
        Portfolio portfolio = findOwnedPortfolio(portfolioId, userEmail);
        portfolio.setName(request.getName().trim());
        portfolio.setDescription(trimToNull(request.getDescription()));
        return toResponse(portfolioRepository.save(portfolio));
    }

    @Transactional
    public void deletePortfolio(UUID portfolioId, String userEmail) {
        // Cascade + orphanRemoval on Portfolio.assets deletes the holdings too.
        portfolioRepository.delete(findOwnedPortfolio(portfolioId, userEmail));
    }

    @Transactional
    public PortfolioAssetResponse addAssetToPortfolio(UUID portfolioId, AddAssetRequest request, String userEmail) {
        Portfolio portfolio = findOwnedPortfolio(portfolioId, userEmail);

        PortfolioAsset newAsset = PortfolioAsset.builder()
                .portfolio(portfolio)
                .symbol(request.getSymbol().trim().toUpperCase(Locale.ROOT))
                .quantity(request.getQuantity())
                .purchasePrice(request.getPurchasePrice())
                .purchaseDate(request.getPurchaseDate())
                .build();

        return toResponse(portfolioAssetRepository.save(newAsset));
    }

    @Transactional(readOnly = true)
    public List<PortfolioAssetResponse> getAssetsForPortfolio(UUID portfolioId, String userEmail) {
        findOwnedPortfolio(portfolioId, userEmail);
        return assetsOf(portfolioId);
    }

    @Transactional(readOnly = true)
    public List<PortfolioAssetResponse> getAllAssetsForUser(String userEmail) {
        return portfolioAssetRepository.findAllByPortfolioUserEmailOrderByPurchaseDateDesc(userEmail).stream()
                .map(PortfolioService::toResponse)
                .toList();
    }

    @Transactional
    public void deleteAssetFromPortfolio(UUID portfolioId, UUID assetId, String userEmail) {
        findOwnedPortfolio(portfolioId, userEmail);

        PortfolioAsset asset = portfolioAssetRepository.findById(assetId)
                .orElseThrow(() -> new ResourceNotFoundException("Asset not found"));

        if (!asset.getPortfolio().getId().equals(portfolioId)) {
            // Do not reveal that the asset exists in another portfolio.
            throw new ResourceNotFoundException("Asset not found");
        }

        asset.getPortfolio().getAssets().remove(asset);
        portfolioAssetRepository.delete(asset);
    }

    // ---- Internal (service-to-service) operations, blocked at the gateway ----

    @Transactional(readOnly = true)
    public List<UUID> getAllPortfolioIds() {
        return portfolioRepository.findAllIds();
    }

    @Transactional(readOnly = true)
    public PortfolioResponse getPortfolioForAnalytics(UUID portfolioId) {
        return portfolioRepository.findById(portfolioId)
                .map(PortfolioService::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Portfolio not found"));
    }

    @Transactional(readOnly = true)
    public List<PortfolioAssetResponse> getAssetsForPortfolioInternal(UUID portfolioId) {
        if (!portfolioRepository.existsById(portfolioId)) {
            throw new ResourceNotFoundException("Portfolio not found");
        }
        return assetsOf(portfolioId);
    }

    // ---- helpers ----

    private Portfolio findOwnedPortfolio(UUID portfolioId, String userEmail) {
        Portfolio portfolio = portfolioRepository.findById(portfolioId)
                .orElseThrow(() -> new ResourceNotFoundException("Portfolio not found"));

        if (!portfolio.getUserEmail().equalsIgnoreCase(userEmail)) {
            throw new ForbiddenException("You do not own this portfolio");
        }
        return portfolio;
    }

    private List<PortfolioAssetResponse> assetsOf(UUID portfolioId) {
        return portfolioAssetRepository.findAllByPortfolioIdOrderByPurchaseDateDesc(portfolioId).stream()
                .map(PortfolioService::toResponse)
                .toList();
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    static PortfolioResponse toResponse(Portfolio portfolio) {
        return new PortfolioResponse(
                portfolio.getId(),
                portfolio.getName(),
                portfolio.getDescription(),
                portfolio.getCreatedAt(),
                portfolio.getUserEmail()
        );
    }

    static PortfolioAssetResponse toResponse(PortfolioAsset asset) {
        return new PortfolioAssetResponse(
                asset.getId(),
                asset.getSymbol(),
                asset.getQuantity(),
                asset.getPurchasePrice(),
                asset.getPurchaseDate(),
                asset.getPortfolio().getId()
        );
    }
}
