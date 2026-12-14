package iscot.enums;

// tipo de dispositivo, serve de quarto argumento dos clientes
// cada dispositivo concreto tem o seu tipo, por exemplo o sensor de luz e o decisor de luz são tipos diferentes
public enum DeviceType {

    LIGHT_SENSOR, TEMPERATURE_SENSOR, HUMIDITY_SENSOR, GROUND_MOISTURE_SENSOR,

    LIGHTING_DECIDER, TEMPERATURE_DECIDER, VENTILATION_DECIDER, IRRIGATION_DECIDER,

    LIGHT_ACTUATOR, AIR_CONDITIONER, VENTILATOR, IRRIGATION_ACTUATOR
}
