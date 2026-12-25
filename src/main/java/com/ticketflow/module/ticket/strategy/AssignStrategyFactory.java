package com.ticketflow.module.ticket.strategy;

import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class AssignStrategyFactory {

    private final Map<AssignStrategyType, AssignStrategy> strategyMap = new EnumMap<>(AssignStrategyType.class);

    public AssignStrategyFactory(List<AssignStrategy> strategies) {
        for (AssignStrategy strategy : strategies) {
            strategyMap.put(strategy.type(), strategy);
        }
    }

    public AssignStrategy get(AssignStrategyType type) {
        AssignStrategy strategy = strategyMap.get(type);
        if (strategy == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不支持的分派策略: " + type);
        }
        return strategy;
    }
}
