package com.genersoft.iot.vmp.mqtt;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UavOnlineStatusServiceTest {
    @SuppressWarnings("unchecked")
    private final RedisTemplate<Object, Object> redis = mock(RedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<Object, Object> values = mock(ValueOperations.class);
    private final UavOnlineStatusService service = new UavOnlineStatusService(redis);
    private final String sn = "1581F5BMD235X0014JPR";
    private final String topic = "thing/product/" + sn + "/osd";

    @Test
    void manualPullWritesTemporaryModeAndPublishesHeartbeat() {
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        ReflectionTestUtils.setField(service, "events", events);
        when(redis.opsForValue()).thenReturn(values);
        service.requestBackgroundPull(sn);
        verify(values).set(sn, 99, 5, TimeUnit.SECONDS);
        verify(events).publishEvent(argThat((UavHeartbeatEvent e) -> e.isRestartConverter() && sn.equals(e.getSn())));
    }

    @Test
    void everyQualifyingMessageRefreshesFiveSecondTtlOnFullSerial() {
        when(redis.opsForValue()).thenReturn(values);
        service.handleMessage(topic, "{\"data\":{\"mode_code\":3}}");
        service.handleMessage(topic, "{\"data\":{\"mode_code\":4}}");
        verify(values).set(sn, 3, 5, TimeUnit.SECONDS);
        verify(values).set(sn, 4, 5, TimeUnit.SECONDS);
    }

    @Test
    void ignoresMissingModeInvalidModeAndUnrelatedTopicsAndSurvivesMalformedJson() {
        service.handleMessage(topic, "{\"data\":{\"mode_code\":-1}}");
        service.handleMessage(topic, "{\"data\":{}}");
        service.handleMessage(topic, "{}");
        service.handleMessage("thing/product/other/osd", "{\"data\":{\"mode_code\":3}}");
        assertDoesNotThrow(() -> service.handleMessage(topic, "bad json"));
        verifyNoInteractions(redis);
    }

    @Test
    void redisWriteFailureDoesNotEscapeMqttCallback() {
        when(redis.opsForValue()).thenReturn(values);
        doThrow(new IllegalStateException("redis unavailable")).when(values).set(sn, 3, 5, TimeUnit.SECONDS);
        assertDoesNotThrow(() -> service.handleMessage(topic, "{\"data\":{\"mode_code\":3}}"));
    }

    @Test
    void onlineOnlyWhileRedisKeyExists() {
        when(redis.hasKey(sn)).thenReturn(true, false, null);
        assertTrue(service.isOnline(sn));
        assertFalse(service.isOnline(sn));
        assertFalse(service.isOnline(sn));
    }
}
