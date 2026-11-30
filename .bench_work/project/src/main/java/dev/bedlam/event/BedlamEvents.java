package dev.bedlam.event;

import dev.bedlam.event.impl.AlienInvasionEvent;
import dev.bedlam.event.impl.AwakeningEvent;
import dev.bedlam.event.impl.DancePartyEvent;
import dev.bedlam.event.impl.EnderParcelsEvent;
import dev.bedlam.event.impl.HellInvasionEvent;
import dev.bedlam.event.impl.IceAgeEvent;
import dev.bedlam.event.impl.MegaBarracksEvent;
import dev.bedlam.event.impl.SuperVolcanoEvent;
import dev.bedlam.event.impl.ChickenJockeysEvent;
import dev.bedlam.event.impl.ChickenRevengeEvent;
import dev.bedlam.event.impl.EclipseEvent;
import dev.bedlam.event.impl.GigaAsteroidEvent;
import dev.bedlam.event.impl.LootRainEvent;
import dev.bedlam.event.impl.MegaTornadoEvent;
import dev.bedlam.event.impl.PotionChaosEvent;
import dev.bedlam.event.impl.SlimeApocalypseEvent;
import dev.bedlam.event.impl.TsunamiEvent;
import dev.bedlam.event.impl.ZeroGravityEvent;
import dev.bedlam.event.impl.ZombieTitanEvent;
import dev.bedlam.event.impl.FrogRainEvent;
import dev.bedlam.event.impl.LondonMessEvent;
import dev.bedlam.event.impl.MeteorShowerEvent;
import dev.bedlam.event.impl.MoonGravityEvent;
import dev.bedlam.event.impl.SizeShiftEvent;
import dev.bedlam.event.impl.SteakRainEvent;
import dev.bedlam.event.impl.TeleportFeverEvent;
import dev.bedlam.event.impl.TimeMadnessEvent;
import dev.bedlam.event.impl.TraderCampEvent;

/** Список всех ивентов. Новый ивент = новый класс в event/impl + одна строка здесь. */
public final class BedlamEvents {
    private BedlamEvents() {}

    public static void registerAll() {
        //                          id                weight  фабрика
        EventManager.register("frog_rain",         10, FrogRainEvent::new);
        EventManager.register("trader_camp",        8, TraderCampEvent::new);
        EventManager.register("london_mess",       10, LondonMessEvent::new);
        EventManager.register("moon_gravity",      10, MoonGravityEvent::new);
        EventManager.register("chicken_jockeys",   10, ChickenJockeysEvent::new);
        EventManager.register("steak_rain",        10, SteakRainEvent::new);
        EventManager.register("meteor_shower",      7, MeteorShowerEvent::new);
        EventManager.register("size_shift",         9, SizeShiftEvent::new);
        EventManager.register("teleport_fever",     8, TeleportFeverEvent::new);
        EventManager.register("time_madness",       8, TimeMadnessEvent::new);

        EventManager.register("giga_asteroid",      6, GigaAsteroidEvent::new);
        EventManager.register("mega_tornado",       6, MegaTornadoEvent::new);
        EventManager.register("tsunami",            6, TsunamiEvent::new);
        EventManager.register("awakening",          9, AwakeningEvent::new);
        EventManager.register("potion_chaos",       9, PotionChaosEvent::new);
        EventManager.register("loot_rain",          8, LootRainEvent::new);
        EventManager.register("zombie_titan",       6, ZombieTitanEvent::new);
        EventManager.register("slime_apocalypse",   8, SlimeApocalypseEvent::new);
        EventManager.register("eclipse",            8, EclipseEvent::new);
        EventManager.register("zero_gravity",       8, ZeroGravityEvent::new);

        EventManager.register("alien_invasion",     5, AlienInvasionEvent::new);
        EventManager.register("mega_barracks",      4, MegaBarracksEvent::new);
        EventManager.register("hell_invasion",      5, HellInvasionEvent::new);
        EventManager.register("super_volcano",      4, SuperVolcanoEvent::new);
        EventManager.register("dance_party",        8, DancePartyEvent::new);
        EventManager.register("ender_parcels",      8, EnderParcelsEvent::new);
        EventManager.register("ice_age",            7, IceAgeEvent::new);

        // вес 0: не выпадает случайно, запускается триггером (см. Triggers) или командой
        EventManager.register("chicken_revenge",    0, ChickenRevengeEvent::new);
    }
}
