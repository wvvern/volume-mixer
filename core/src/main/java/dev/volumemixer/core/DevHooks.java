package dev.volumemixer.core;

public interface DevHooks {
    DevHooks NONE = new DevHooks() {};

    default void tick() {}
}
