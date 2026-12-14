package com.genersoft.iot.vmp.mqtt;

/** OSD 或手动拉流写入在线状态后发布。 */
public class UavHeartbeatEvent {
    private final String sn;

    public UavHeartbeatEvent(String sn) {
        this.sn = sn;
    }

    public String getSn() {
        return sn;
    }
}
