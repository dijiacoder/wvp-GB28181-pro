package com.genersoft.iot.vmp.mqtt;

/** OSD 或手动拉流写入在线状态后发布。 */
public class UavHeartbeatEvent {
    private final String sn;

    private final boolean restartConverter;

    public UavHeartbeatEvent(String sn) {
        this(sn, false);
    }

    public UavHeartbeatEvent(String sn, boolean restartConverter) {
        this.restartConverter = restartConverter;
        this.sn = sn;
    }

    public boolean isRestartConverter() {
        return restartConverter;
    }

    public String getSn() {
        return sn;
    }
}
