package com.harmoni.pos.order.model.recommendation;

import lombok.Data;

/**
 * Raw candidate occurrence count from order history.
 */
@Data
public class RecommendationCandidate {
    private Integer productId;
    private long occurrences;
}
