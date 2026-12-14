package com.genersoft.iot.vmp.mqtt;

import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.concurrent.TimeUnit;

/** MQTT 状态心跳；完整无人机序列号作为 Redis key，mode_code 作为 value。 */
@Slf4j
@Service
public class UavOnlineStatusService {
    public static final long ONLINE_TIMEOUT_SECONDS = 5;
    private final RedisTemplate<Object, Object> redisTemplate;

    public UavOnlineStatusService(RedisTemplate<Object, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Autowired
    private ApplicationEventPublisher events;

    public void handleMessage(String topic, String payload) {
        String[] parts = topic.split("/", -1);
        if (parts.length != 4 || !"thing".equals(parts[0]) || !"product".equals(parts[1])
                || !"osd".equals(parts[3]) || !parts[2].contains("1581")) {
            return;
        }
        String uavSN = parts[2];
        try {
            JSONObject json = JSONObject.parseObject(payload);
            JSONObject data = json == null ? null : json.getJSONObject("data");
            Integer modeCode = data == null ? null : data.getInteger("mode_code");
            if (modeCode != null && modeCode >= 1) {
                heartbeat(uavSN, modeCode, false);
            }
        } catch (Exception e) {
            // 单条坏消息或 Redis 故障不能使 MQTT 回调抛出异常而断开连接。
            log.warn("[MQTT] 处理无人机状态失败，uavSN={}", uavSN, e);
        }
    }

    public void requestBackgroundPull(String uavSN) {
        heartbeat(uavSN, 99, true);
    }

    private void heartbeat(String uavSN, int modeCode, boolean restartConverter) {
        redisTemplate.opsForValue().set(uavSN, modeCode, ONLINE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        if (events != null) {
            events.publishEvent(new UavHeartbeatEvent(uavSN, restartConverter));
        }
    }

    public boolean isOnline(String uavSN) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(uavSN));
    }
}
