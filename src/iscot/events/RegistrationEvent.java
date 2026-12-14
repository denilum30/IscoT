package iscot.events;

import iscot.enums.Areas;
import iscot.enums.DeviceType;
import iscot.enums.Type;

// primeiro objeto que um cliente envia ao servidor, diz em que area esta, que categoria tem
// e que dispositivo concreto é
public class RegistrationEvent extends Event {
    private final Type type;               // sensor, decisor ou atuador
    private final DeviceType deviceType;   // dispositivo concreto, por exemplo sensor de luz

    public RegistrationEvent(Areas area, Type type, DeviceType deviceType) {
        super(area);
        this.type = type;
        this.deviceType = deviceType;
    }

    public Type getType() {
        return type;
    }

    public DeviceType getDeviceType() {
        return deviceType;
    }

    @Override
    public String toString() {
        return "RegistrationEvent{" +
                "area=" + getArea() +
                ", timestamp=" + getTimestamp() +
                ", type=" + type +
                ", deviceType=" + deviceType +
                '}';
    }
}
