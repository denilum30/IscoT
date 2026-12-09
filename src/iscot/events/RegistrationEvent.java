package iscot.events;

import iscot.enums.Areas; 
import iscot.enums.Type;

public class RegistrationEvent extends Event {
    private final Type type;
    private final Class<?> targetEventClass; // guarda o tipo de evento/ordem que o cliente trata

    // Construtor principal
    public RegistrationEvent(Areas area, Type type, Class<?> targetEventClass) {
        super(area);
        this.type = type;
        this.targetEventClass = targetEventClass;
    }

    // Construtor secundário/conveniência (caso o cliente não especifique uma classe)
    public RegistrationEvent(Areas area, Type type) {
        this(area, type, null);
    }

    public Type getType() { 
        return type;
    }

    public Class<?> getTargetEventClass() {
        return targetEventClass;
    }

    @Override 
    public String toString() {
        return "RegistrationEvent{" +
                "area=" + getArea() +
                ", timestamp=" + getTimestamp() +
                ", type=" + type +
                ", targetEventClass=" + (targetEventClass != null ? targetEventClass.getSimpleName() : "null") +
                '}';
    }
}