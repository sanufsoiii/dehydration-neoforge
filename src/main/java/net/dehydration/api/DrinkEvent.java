package net.dehydration.api;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The {@link DrinkEvent} is invoked whenever a {@link DrinkItem} is drunk and is a place to handle thirst.
 * <br>
 * The actual listeners for this event should be implemented using the {@link DehydrationAPI} interface.
 */
public interface DrinkEvent {
    void onDrink(ItemStack stack, Player playerEntity);

    /**
     * Same usage as the Fabric version: {@code DrinkEvent.EVENT.register(listener)} and
     * {@code DrinkEvent.EVENT.invoker().onDrink(stack, player)}. Listeners run in registration order.
     */
    Listeners EVENT = new Listeners();

    /** Replacement for Fabric's {@code EventFactory.createArrayBacked}: a list of listeners and an invoker over it. */
    final class Listeners {
        private final List<DrinkEvent> listeners = new CopyOnWriteArrayList<>();
        private final DrinkEvent invoker = (stack, playerEntity) -> {
            for (DrinkEvent listener : this.listeners) {
                listener.onDrink(stack, playerEntity);
            }
        };

        private Listeners() {
        }

        public void register(DrinkEvent listener) {
            this.listeners.add(Objects.requireNonNull(listener, "Tried to register a null listener!"));
        }

        public DrinkEvent invoker() {
            return this.invoker;
        }
    }
}
