package dev.bedlam.event;

import net.minecraft.network.chat.Component;

/**
 * Один запуск ивента = один новый экземпляр (см. EventManager.register),
 * поэтому состояние можно спокойно хранить в полях.
 */
public abstract class BedlamEvent {

    /** Огромная надпись посреди экрана. */
    public abstract Component title();

    /** Подпись под надписью. */
    public abstract Component subtitle();

    public abstract int durationTicks();

    /** Вернуть false, если ивент не может стартовать (тогда выберется другой). Ничего не оставлять после себя. */
    public boolean onStart(EventContext ctx) {
        return true;
    }

    /** Каждый серверный тик; age = сколько тиков идёт ивент (с 0). */
    public void onTick(EventContext ctx, int age) {}

    /** Уборка: вернуть погоду/блоки/атрибуты. Вызывается и при /bedlam stop, и при остановке сервера. */
    public void onEnd(EventContext ctx) {}
}
