package com.ticketflow.module.notify.strategy;

import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import com.ticketflow.module.notify.enums.NotifyChannel;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class NotifyStrategyFactory {

    private final Map<NotifyChannel, NotifyStrategy> strategyMap = new EnumMap<>(NotifyChannel.class);

    public NotifyStrategyFactory(List<NotifyStrategy> strategies) {
        for (NotifyStrategy strategy : strategies) {
            strategyMap.put(strategy.channel(), strategy);
        }
    }

    public void send(NotifyChannel channel, Long userId, Long ticketId, String title, String content) {
        NotifyStrategy strategy = strategyMap.get(channel);
        if (strategy == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不支持的通知渠道: " + channel);
        }
        strategy.send(userId, ticketId, title, content);
    }
}
