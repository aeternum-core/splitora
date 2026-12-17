package com.splitora.service.strategy;

import com.splitora.entity.enums.SplitMethod;
import com.splitora.exception.InvalidFinancialOperationException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Resolves the appropriate SplitStrategy implementation polymorphically.
 */
@Component
public class SplitStrategyFactory {

    private final Map<SplitMethod, SplitStrategy> strategies = new EnumMap<>(SplitMethod.class);

    public SplitStrategyFactory(List<SplitStrategy> strategyList) {
        for (SplitStrategy strategy : strategyList) {
            strategies.put(strategy.getMethod(), strategy);
        }
    }

    public SplitStrategy getStrategy(SplitMethod method) {
        if (method == null || !strategies.containsKey(method)) {
            throw new InvalidFinancialOperationException("Unsupported split method: " + method);
        }
        return strategies.get(method);
    }
}
