package dev.anya.inventoryflow.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Plans ordinary left/right PICKUP clicks in an explicitly bounded region of plain slots.
 *
 * <p>This class has no Minecraft or networking dependency. It does not create, alter or serialize
 * game item data. An integration must build collision-free identities from the exact observed
 * item and components, validate the complete region, then check each step against authoritative
 * server updates before sending another click. The maximum for an identity must be valid in
 * every slot of the region; restricted or varying-capacity slots are not represented here.</p>
 */
public final class ClickPlanner {
    public static final int MAX_SLOTS = 128;
    public static final int MAX_CLICKS = 2048;
    public static final int MAX_STACK_SIZE = 999;

    private ClickPlanner() {}

    /** Identity includes all components. The sort key is normally the namespaced item ID. */
    public record ItemKey(String identity, String sortKey, int maxCount) {
        public ItemKey {
            if (identity == null || identity.isBlank() || sortKey == null || sortKey.isBlank()) {
                throw new IllegalArgumentException("Item identity and sort key must not be blank");
            }
            if (maxCount < 1 || maxCount > MAX_STACK_SIZE) {
                throw new IllegalArgumentException("Unsupported stack maximum: " + maxCount);
            }
        }
    }

    public record Stack(ItemKey key, int count) {
        public static final Stack EMPTY = new Stack(null, 0);

        public Stack {
            if (count == 0) {
                if (key != null) {
                    throw new IllegalArgumentException("Empty stacks must use a null key");
                }
            } else if (key == null || count < 0 || count > key.maxCount()) {
                throw new IllegalArgumentException("Stack count exceeds its exact identity's capacity");
            }
        }

        public boolean isEmpty() {
            return count == 0;
        }

        public Stack withCount(int amount) {
            if (amount == 0) {
                return EMPTY;
            }
            if (key == null) {
                throw new IllegalArgumentException("An empty stack has no identity to increase");
            }
            return new Stack(key, amount);
        }
    }

    public record Snapshot(List<Stack> slots, Stack cursor) {
        public Snapshot {
            Objects.requireNonNull(slots, "slots");
            Objects.requireNonNull(cursor, "cursor");
            if (slots.size() > MAX_SLOTS) {
                throw new IllegalArgumentException("Region exceeds " + MAX_SLOTS + " slots");
            }
            slots = List.copyOf(slots);
            Map<String, ItemKey> identities = new HashMap<>();
            for (Stack stack : slots) {
                validateIdentity(identities, stack);
            }
            validateIdentity(identities, cursor);
        }

        /** Includes cursor contents, so an interrupted plan can be checked without losing items. */
        public Map<ItemKey, Integer> totals() {
            Map<ItemKey, Integer> totals = new LinkedHashMap<>();
            for (Stack stack : slots) {
                addTotal(totals, stack);
            }
            addTotal(totals, cursor);
            return Map.copyOf(totals);
        }
    }

    /** A region-relative slot index and a vanilla PICKUP mouse button (0 left, 1 right). */
    public record Click(int slot, int button) {
        public Click {
            if (slot < 0 || (button != 0 && button != 1)) {
                throw new IllegalArgumentException("Only bounded left/right PICKUP clicks are supported");
            }
        }
    }

    public record Step(Click click, Snapshot before, Snapshot after) {
        public Step {
            Objects.requireNonNull(click, "click");
            Objects.requireNonNull(before, "before");
            Objects.requireNonNull(after, "after");
        }
    }

    public record Plan(Snapshot initial, List<Step> steps) {
        public Plan {
            Objects.requireNonNull(initial, "initial");
            steps = List.copyOf(steps);
            if (steps.size() > MAX_CLICKS) {
                throw new PlanningException("Click budget exceeded");
            }
            Snapshot preceding = initial;
            Map<ItemKey, Integer> totals = initial.totals();
            for (Step step : steps) {
                if (!preceding.equals(step.before())
                        || !apply(step.before(), step.click()).equals(step.after())
                        || !totals.equals(step.after().totals())) {
                    throw new PlanningException("Plan is discontinuous or changes item totals");
                }
                preceding = step.after();
            }
        }

        public Snapshot result() {
            return steps.isEmpty() ? initial : steps.getLast().after();
        }

        public boolean isEmpty() {
            return steps.isEmpty();
        }
    }

    public static final class PlanningException extends IllegalArgumentException {
        public PlanningException(String message) {
            super(message);
        }
    }

    /** Empty slots sort last; full stacks of an exact identity precede its remaining partial stack. */
    public static final Comparator<Stack> SORT_ORDER = Comparator
            .comparing(Stack::isEmpty)
            .thenComparing(stack -> stack.isEmpty() ? "" : stack.key().sortKey())
            .thenComparing(stack -> stack.isEmpty() ? "" : stack.key().identity())
            .thenComparing(Comparator.comparingInt(Stack::count).reversed());

    /**
     * Consolidates equal identities, then sorts only the supplied region. A nonempty cursor is
     * refused because it belongs to the player and has no established return location.
     */
    public static Plan sort(Snapshot initial) {
        requireEmptyCursor(initial);
        Builder plan = new Builder(initial);

        // Consolidate toward the first occurrence of an exact identity. Every temporary cursor
        // is returned to its original source before continuing.
        for (int destination = 0; destination < initial.slots().size(); destination++) {
            Stack target = plan.at(destination);
            if (target.isEmpty()) {
                continue;
            }
            for (int source = destination + 1;
                    source < initial.slots().size() && plan.at(destination).count() < target.key().maxCount();
                    source++) {
                if (!sameKind(plan.at(destination), plan.at(source))) {
                    continue;
                }
                plan.click(source, 0);
                plan.click(destination, 0);
                if (!plan.cursor().isEmpty()) {
                    plan.click(source, 0);
                }
            }
        }

        List<Stack> ordered = new ArrayList<>(plan.current.slots());
        ordered.sort(SORT_ORDER);
        for (int destination = 0; destination < ordered.size(); destination++) {
            Stack wanted = ordered.get(destination);
            if (plan.at(destination).equals(wanted)) {
                continue;
            }
            int source = -1;
            for (int candidate = destination + 1; candidate < ordered.size(); candidate++) {
                if (plan.at(candidate).equals(wanted)) {
                    source = candidate;
                    break;
                }
            }
            if (source < 0 || wanted.isEmpty()) {
                throw new PlanningException("Unable to derive a conservative slot permutation");
            }
            plan.click(source, 0);
            plan.click(destination, 0);
            if (!plan.cursor().isEmpty()) {
                plan.click(source, 0);
            }
            if (!plan.at(destination).equals(wanted)) {
                throw new PlanningException("Sort step did not reach the exact expected stack");
            }
        }
        if (!plan.cursor().isEmpty() || !plan.current.slots().equals(ordered)) {
            throw new PlanningException("Sort did not finish with the expected empty cursor");
        }
        return plan.finish();
    }

    /** Moves exactly one item, or returns a no-op if no compatible destination space exists. */
    public static Plan transferOne(Snapshot initial, int source, int destination) {
        requireEmptyCursor(initial);
        validateSlot(initial, source);
        validateSlot(initial, destination);
        Builder plan = new Builder(initial);
        if (source == destination || !canInsert(initial.slots().get(source), initial.slots().get(destination))) {
            return plan.finish();
        }
        plan.click(source, 0);
        plan.click(destination, 1);
        if (!plan.cursor().isEmpty()) {
            plan.click(source, 0);
        }
        return plan.finish();
    }

    /** Moves as much of a stack as fits without swapping an unrelated destination item. */
    public static Plan moveStack(Snapshot initial, int source, int destination) {
        requireEmptyCursor(initial);
        validateSlot(initial, source);
        validateSlot(initial, destination);
        Builder plan = new Builder(initial);
        if (source == destination || !canInsert(initial.slots().get(source), initial.slots().get(destination))) {
            return plan.finish();
        }
        plan.click(source, 0);
        plan.click(destination, 0);
        if (!plan.cursor().isEmpty()) {
            plan.click(source, 0);
        }
        return plan.finish();
    }

    /**
     * Collects matching items into a held cursor. Partial collection needs one empty plain slot
     * in this same bounded region as temporary space; if none exists the operation is a no-op.
     */
    public static Plan gather(Snapshot initial, int source) {
        validateSlot(initial, source);
        Builder plan = new Builder(initial);
        Stack held = initial.cursor();
        Stack donor = initial.slots().get(source);
        if (!sameKind(held, donor) || held.count() == held.key().maxCount()) {
            return plan.finish();
        }
        if (held.count() + donor.count() <= held.key().maxCount()) {
            plan.click(source, 0);
            plan.click(source, 0);
            return plan.finish();
        }

        int temporary = -1;
        for (int i = 0; i < initial.slots().size(); i++) {
            if (i != source && initial.slots().get(i).isEmpty()) {
                temporary = i;
                break;
            }
        }
        if (temporary < 0) {
            return plan.finish();
        }
        plan.click(temporary, 0);
        plan.click(source, 0);
        plan.click(temporary, 0);
        plan.click(source, 0);
        plan.click(temporary, 0);
        return plan.finish();
    }

    /** Places one held item without swapping, matching conservative right-button drag behavior. */
    public static Plan distribute(Snapshot initial, int destination) {
        validateSlot(initial, destination);
        Builder plan = new Builder(initial);
        if (canInsert(initial.cursor(), initial.slots().get(destination))) {
            plan.click(destination, 1);
        }
        return plan.finish();
    }

    /** Primitive for a user-requested pickup in an already validated plain slot. */
    public static Plan singleClick(Snapshot initial, int slot, int button) {
        validateSlot(initial, slot);
        Builder plan = new Builder(initial);
        plan.click(slot, button);
        return plan.finish();
    }

    /** Pure model of normal vanilla left/right PICKUP behavior for unrestricted, uniform slots. */
    public static Snapshot apply(Snapshot before, Click click) {
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(click, "click");
        validateSlot(before, click.slot());
        List<Stack> slots = new ArrayList<>(before.slots());
        Stack target = slots.get(click.slot());
        Stack cursor = before.cursor();

        if (cursor.isEmpty()) {
            if (!target.isEmpty()) {
                int take = click.button() == 0 ? target.count() : (target.count() + 1) / 2;
                cursor = target.withCount(take);
                target = target.withCount(target.count() - take);
            }
        } else if (target.isEmpty()) {
            int deposit = click.button() == 0 ? cursor.count() : 1;
            target = cursor.withCount(deposit);
            cursor = cursor.withCount(cursor.count() - deposit);
        } else if (sameKind(cursor, target)) {
            int requested = click.button() == 0 ? cursor.count() : 1;
            int deposit = Math.min(requested, target.key().maxCount() - target.count());
            target = target.withCount(target.count() + deposit);
            cursor = cursor.withCount(cursor.count() - deposit);
        } else {
            Stack previousTarget = target;
            target = cursor;
            cursor = previousTarget;
        }
        slots.set(click.slot(), target);
        return new Snapshot(slots, cursor);
    }

    private static boolean sameKind(Stack first, Stack second) {
        return !first.isEmpty() && !second.isEmpty() && first.key().equals(second.key());
    }

    private static boolean canInsert(Stack source, Stack destination) {
        return !source.isEmpty() && (destination.isEmpty()
                || (sameKind(source, destination) && destination.count() < destination.key().maxCount()));
    }

    private static void requireEmptyCursor(Snapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (!snapshot.cursor().isEmpty()) {
            throw new PlanningException("Put the held cursor stack away before this operation");
        }
    }

    private static void validateSlot(Snapshot snapshot, int slot) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (slot < 0 || slot >= snapshot.slots().size()) {
            throw new IllegalArgumentException("Slot is outside the explicitly bounded region: " + slot);
        }
    }

    private static void validateIdentity(Map<String, ItemKey> identities, Stack stack) {
        Objects.requireNonNull(stack, "stack");
        if (!stack.isEmpty()) {
            ItemKey prior = identities.putIfAbsent(stack.key().identity(), stack.key());
            if (prior != null && !prior.equals(stack.key())) {
                throw new IllegalArgumentException("One exact identity has conflicting metadata");
            }
        }
    }

    private static void addTotal(Map<ItemKey, Integer> totals, Stack stack) {
        if (!stack.isEmpty()) {
            totals.merge(stack.key(), stack.count(), Integer::sum);
        }
    }

    private static final class Builder {
        private final Snapshot initial;
        private final List<Step> steps = new ArrayList<>();
        private Snapshot current;

        private Builder(Snapshot initial) {
            this.initial = initial;
            this.current = initial;
        }

        private Stack at(int slot) {
            return current.slots().get(slot);
        }

        private Stack cursor() {
            return current.cursor();
        }

        private void click(int slot, int button) {
            Click click = new Click(slot, button);
            Snapshot after = apply(current, click);
            if (after.equals(current)) {
                return;
            }
            if (steps.size() == MAX_CLICKS) {
                throw new PlanningException("Click budget exceeded");
            }
            steps.add(new Step(click, current, after));
            current = after;
        }

        private Plan finish() {
            return new Plan(initial, steps);
        }
    }
}
