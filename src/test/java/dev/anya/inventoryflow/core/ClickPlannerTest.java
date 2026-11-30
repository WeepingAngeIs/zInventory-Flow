package dev.anya.inventoryflow.core;

import static dev.anya.inventoryflow.core.ClickPlanner.Stack.EMPTY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.anya.inventoryflow.core.ClickPlanner.Click;
import dev.anya.inventoryflow.core.ClickPlanner.ItemKey;
import dev.anya.inventoryflow.core.ClickPlanner.Plan;
import dev.anya.inventoryflow.core.ClickPlanner.Snapshot;
import dev.anya.inventoryflow.core.ClickPlanner.Stack;
import dev.anya.inventoryflow.core.ClickPlanner.Step;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ClickPlannerTest {
    private static final ItemKey APPLE = key("minecraft:apple|components={}", "minecraft:apple", 64);
    private static final ItemKey BREAD = key("minecraft:bread|components={}", "minecraft:bread", 64);
    private static final ItemKey COBBLE = key("minecraft:cobblestone|components={}", "minecraft:cobblestone", 64);

    @Test
    void sortConsolidatesAndOrdersWithoutChangingAnyExactItemTotal() {
        Snapshot before = snapshot(EMPTY,
                stack(BREAD, 5), stack(APPLE, 32), stack(APPLE, 40), stack(BREAD, 63), EMPTY, stack(COBBLE, 1));

        Plan plan = ClickPlanner.sort(before);

        assertEquals(List.of(stack(APPLE, 64), stack(APPLE, 8), stack(BREAD, 64),
                stack(BREAD, 4), stack(COBBLE, 1), EMPTY), plan.result().slots());
        assertEquals(EMPTY, plan.result().cursor());
        assertConservedAtEveryClick(plan);
        assertTrue(ClickPlanner.sort(plan.result()).isEmpty(), "A sorted inventory must need no further clicks");
    }

    @Test
    void sameItemWithDifferentComponentsNeverMerges() {
        ItemKey plain = key("minecraft:diamond|components={}", "minecraft:diamond", 64);
        ItemKey named = key("minecraft:diamond|custom_name=Anya", "minecraft:diamond", 64);
        ItemKey enchanted = key("minecraft:diamond|enchantments=glint", "minecraft:diamond", 64);
        ItemKey contained = key("mod:bag|container=[diamondx3]", "mod:bag", 1);
        Snapshot before = snapshot(EMPTY, stack(named, 7), stack(plain, 42), stack(enchanted, 9),
                stack(named, 11), stack(plain, 34), stack(contained, 1));

        Plan plan = ClickPlanner.sort(before);

        assertEquals(Map.of(plain, 76, named, 18, enchanted, 9, contained, 1), plan.result().totals());
        assertEquals(2, plan.result().slots().stream().filter(s -> plain.equals(s.key())).count());
        assertEquals(1, plan.result().slots().stream().filter(s -> named.equals(s.key())).count());
        assertEquals(1, plan.result().slots().stream().filter(s -> enchanted.equals(s.key())).count());
        assertConservedAtEveryClick(plan);
    }

    @Test
    void unstackableDamageAndCustomDataVariantsKeepTheirIdentity() {
        ItemKey swordFresh = key("minecraft:diamond_sword|damage=0;name=Anya", "minecraft:diamond_sword", 1);
        ItemKey swordUsed = key("minecraft:diamond_sword|damage=999;name=Anya", "minecraft:diamond_sword", 1);
        ItemKey swordEnchanted = key("minecraft:diamond_sword|damage=0;enchantments=mending", "minecraft:diamond_sword", 1);
        Snapshot before = snapshot(EMPTY, stack(swordUsed, 1), EMPTY, stack(swordFresh, 1), stack(swordEnchanted, 1));

        Plan plan = ClickPlanner.sort(before);

        assertEquals(before.totals(), plan.result().totals());
        assertEquals(3, plan.result().slots().stream().filter(s -> !s.isEmpty()).count());
        assertConservedAtEveryClick(plan);
    }

    @Test
    void emptyAndSingleSlotRegionsNeedNoClicks() {
        assertTrue(ClickPlanner.sort(snapshot(EMPTY)).isEmpty());
        assertTrue(ClickPlanner.sort(snapshot(EMPTY, EMPTY)).isEmpty());
        assertTrue(ClickPlanner.sort(snapshot(EMPTY, stack(APPLE, 7))).isEmpty());
    }

    @Test
    void sortAndTransfersRefuseAPlayersHeldCursorStack() {
        Snapshot held = snapshot(stack(APPLE, 3), stack(BREAD, 8), EMPTY);
        assertThrows(ClickPlanner.PlanningException.class, () -> ClickPlanner.sort(held));
        assertThrows(ClickPlanner.PlanningException.class, () -> ClickPlanner.transferOne(held, 0, 1));
        assertThrows(ClickPlanner.PlanningException.class, () -> ClickPlanner.moveStack(held, 0, 1));
        assertEquals(stack(APPLE, 3), held.cursor());
        assertEquals(stack(BREAD, 8), held.slots().getFirst());
    }

    @Test
    void scrollMovesExactlyOneAndRestoresTheCursor() {
        Snapshot before = snapshot(EMPTY, stack(APPLE, 12), stack(APPLE, 62), stack(BREAD, 4));
        Plan plan = ClickPlanner.transferOne(before, 0, 1);

        assertEquals(List.of(new Click(0, 0), new Click(1, 1), new Click(0, 0)), clicks(plan));
        assertEquals(snapshot(EMPTY, stack(APPLE, 11), stack(APPLE, 63), stack(BREAD, 4)), plan.result());
        assertConservedAtEveryClick(plan);
    }

    @Test
    void scrollingTheLastItemNeedsNoEmptyReturnClick() {
        Plan plan = ClickPlanner.transferOne(snapshot(EMPTY, stack(APPLE, 1), EMPTY), 0, 1);
        assertEquals(List.of(new Click(0, 0), new Click(1, 1)), clicks(plan));
        assertEquals(snapshot(EMPTY, EMPTY, stack(APPLE, 1)), plan.result());
        assertConservedAtEveryClick(plan);
    }

    @Test
    void scrollingNeverSwapsOtherItemsOrTouchesAFullDestination() {
        Snapshot unrelated = snapshot(EMPTY, stack(APPLE, 8), stack(BREAD, 8));
        Snapshot full = snapshot(EMPTY, stack(APPLE, 8), stack(APPLE, 64));
        assertEquals(unrelated, ClickPlanner.transferOne(unrelated, 0, 1).result());
        assertTrue(ClickPlanner.transferOne(unrelated, 0, 1).isEmpty());
        assertTrue(ClickPlanner.transferOne(full, 0, 1).isEmpty());
        assertTrue(ClickPlanner.transferOne(unrelated, 0, 0).isEmpty());
        assertTrue(ClickPlanner.transferOne(snapshot(EMPTY, EMPTY, EMPTY), 0, 1).isEmpty());
    }

    @Test
    void stackMoveReturnsAnyUnplacedRemainderToItsSource() {
        Plan plan = ClickPlanner.moveStack(snapshot(EMPTY, stack(APPLE, 50), stack(APPLE, 40)), 0, 1);
        assertEquals(snapshot(EMPTY, stack(APPLE, 26), stack(APPLE, 64)), plan.result());
        assertEquals(3, plan.steps().size());
        assertConservedAtEveryClick(plan);

        Plan intoEmpty = ClickPlanner.moveStack(snapshot(EMPTY, stack(BREAD, 9), EMPTY), 0, 1);
        assertEquals(snapshot(EMPTY, EMPTY, stack(BREAD, 9)), intoEmpty.result());
        assertEquals(2, intoEmpty.steps().size());
        assertTrue(ClickPlanner.moveStack(snapshot(EMPTY, stack(APPLE, 5), stack(BREAD, 6)), 0, 1).isEmpty());
    }

    @Test
    void gatherCollectsWholeCompatibleStackIntoHeldCursor() {
        Plan plan = ClickPlanner.gather(snapshot(stack(APPLE, 10), stack(APPLE, 20), stack(BREAD, 5)), 0);
        assertEquals(snapshot(stack(APPLE, 30), EMPTY, stack(BREAD, 5)), plan.result());
        assertEquals(List.of(new Click(0, 0), new Click(0, 0)), clicks(plan));
        assertConservedAtEveryClick(plan);
    }

    @Test
    void partialGatherRestoresItsTemporarySlotAndKeepsRemainderAtSource() {
        Snapshot before = snapshot(stack(APPLE, 20), stack(APPLE, 60), EMPTY, stack(BREAD, 4));
        Plan plan = ClickPlanner.gather(before, 0);

        assertEquals(snapshot(stack(APPLE, 64), stack(APPLE, 16), EMPTY, stack(BREAD, 4)), plan.result());
        assertEquals(List.of(new Click(1, 0), new Click(0, 0), new Click(1, 0), new Click(0, 0), new Click(1, 0)), clicks(plan));
        assertConservedAtEveryClick(plan);
    }

    @Test
    void partialGatherWithoutSafeTemporarySpaceIsANoOp() {
        Snapshot full = snapshot(stack(APPLE, 20), stack(APPLE, 60), stack(BREAD, 4));
        assertTrue(ClickPlanner.gather(full, 0).isEmpty());
        assertEquals(full, ClickPlanner.gather(full, 0).result());
        assertTrue(ClickPlanner.gather(snapshot(stack(APPLE, 64), stack(APPLE, 1), EMPTY), 0).isEmpty());
        assertTrue(ClickPlanner.gather(snapshot(stack(BREAD, 4), stack(APPLE, 1), EMPTY), 0).isEmpty());
        assertTrue(ClickPlanner.gather(snapshot(EMPTY, stack(APPLE, 1), EMPTY), 0).isEmpty());
    }

    @Test
    void rightDragPlacesOneAndNeverReplacesAnUnrelatedStack() {
        Plan plan = ClickPlanner.distribute(snapshot(stack(APPLE, 4), EMPTY, stack(BREAD, 1)), 0);
        assertEquals(snapshot(stack(APPLE, 3), stack(APPLE, 1), stack(BREAD, 1)), plan.result());
        assertEquals(List.of(new Click(0, 1)), clicks(plan));
        assertConservedAtEveryClick(plan);
        assertTrue(ClickPlanner.distribute(plan.result(), 1).isEmpty());
        assertTrue(ClickPlanner.distribute(snapshot(stack(APPLE, 1), stack(APPLE, 64)), 0).isEmpty());
        assertTrue(ClickPlanner.distribute(snapshot(EMPTY, EMPTY), 0).isEmpty());
    }

    @Test
    void primitiveRightPickupUsesCeilingHalfAndDifferentItemsSwapNormally() {
        Plan half = ClickPlanner.singleClick(snapshot(EMPTY, stack(APPLE, 7)), 0, 1);
        assertEquals(snapshot(stack(APPLE, 4), stack(APPLE, 3)), half.result());
        assertConservedAtEveryClick(half);
        Plan swap = ClickPlanner.singleClick(snapshot(stack(BREAD, 2), stack(APPLE, 7)), 0, 0);
        assertEquals(snapshot(stack(APPLE, 7), stack(BREAD, 2)), swap.result());
        assertConservedAtEveryClick(swap);
    }

    @Test
    void snapshotsAreImmutableAndRejectAmbiguousIdentityMetadata() {
        List<Stack> mutable = new ArrayList<>(List.of(stack(APPLE, 3)));
        Snapshot snapshot = new Snapshot(mutable, EMPTY);
        mutable.clear();
        assertEquals(1, snapshot.slots().size());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.slots().clear());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.totals().clear());

        ItemKey conflictingCapacity = key(APPLE.identity(), APPLE.sortKey(), 16);
        ItemKey conflictingSort = key(APPLE.identity(), "other:sort", 64);
        assertThrows(IllegalArgumentException.class,
                () -> snapshot(EMPTY, stack(APPLE, 1), stack(conflictingCapacity, 1)));
        assertThrows(IllegalArgumentException.class,
                () -> snapshot(stack(conflictingSort, 1), stack(APPLE, 1)));
    }

    @Test
    void rejectsInvalidStacksClicksRegionsAndOverlongPlans() {
        assertThrows(IllegalArgumentException.class, () -> stack(APPLE, 65));
        assertThrows(IllegalArgumentException.class, () -> stack(APPLE, -1));
        assertThrows(IllegalArgumentException.class, () -> new Stack(APPLE, 0));
        assertThrows(IllegalArgumentException.class, () -> new Stack(null, 1));
        assertThrows(IllegalArgumentException.class, () -> key("", "a", 64));
        assertThrows(IllegalArgumentException.class, () -> key("a", "", 64));
        assertThrows(IllegalArgumentException.class, () -> key("a", "a", 0));
        assertThrows(IllegalArgumentException.class, () -> key("a", "a", ClickPlanner.MAX_STACK_SIZE + 1));
        assertThrows(IllegalArgumentException.class, () -> new Click(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Click(0, 2));
        assertThrows(IllegalArgumentException.class,
                () -> new Snapshot(Collections.nCopies(ClickPlanner.MAX_SLOTS + 1, EMPTY), EMPTY));
        Snapshot single = snapshot(EMPTY, EMPTY);
        assertThrows(IllegalArgumentException.class, () -> ClickPlanner.singleClick(single, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> ClickPlanner.transferOne(single, 0, 99));
        assertThrows(IllegalArgumentException.class, () -> ClickPlanner.moveStack(single, -1, 0));
        Step noOp = new Step(new Click(0, 0), single, single);
        assertThrows(ClickPlanner.PlanningException.class,
                () -> new Plan(single, Collections.nCopies(ClickPlanner.MAX_CLICKS + 1, noOp)));
    }

    @Test
    void publicPlanCannotHideCreatedItemsOrAChangedClickResult() {
        Snapshot before = snapshot(EMPTY, stack(APPLE, 7), EMPTY);
        Snapshot forged = snapshot(EMPTY, stack(APPLE, 64), EMPTY);
        assertThrows(ClickPlanner.PlanningException.class,
                () -> new Plan(before, List.of(new Step(new Click(0, 0), before, forged))));
        Snapshot unrelated = snapshot(EMPTY, EMPTY, stack(APPLE, 7));
        assertThrows(ClickPlanner.PlanningException.class,
                () -> new Plan(before, List.of(new Step(new Click(0, 0), unrelated, unrelated))));
    }

    @Test
    void randomizedSortsPreserveEveryComponentVariantAndStayWithinClickBudget() {
        Random random = new Random(0x1F10_2026L);
        List<ItemKey> variants = List.of(
                APPLE, BREAD, COBBLE,
                key("minecraft:ender_pearl|components={}", "minecraft:ender_pearl", 16),
                key("minecraft:apple|custom_name=Anya", "minecraft:apple", 64),
                key("mod:tool|damage=8", "mod:tool", 1),
                key("mod:tool|damage=90", "mod:tool", 1),
                key("mod:component_stack|contents=A", "mod:component_stack", 32));

        for (int example = 0; example < 300; example++) {
            int size = example == 0 ? ClickPlanner.MAX_SLOTS : 1 + random.nextInt(54);
            List<Stack> slots = new ArrayList<>();
            for (int slot = 0; slot < size; slot++) {
                ItemKey key = variants.get(random.nextInt(variants.size()));
                slots.add(random.nextInt(5) == 0 ? EMPTY : stack(key, 1 + random.nextInt(key.maxCount())));
            }
            Snapshot before = new Snapshot(slots, EMPTY);
            Plan plan = ClickPlanner.sort(before);
            assertEquals(before.totals(), plan.result().totals(), "Example " + example);
            assertEquals(EMPTY, plan.result().cursor(), "Example " + example);
            assertTrue(plan.steps().size() <= ClickPlanner.MAX_CLICKS);
            for (int slot = 1; slot < size; slot++) {
                assertTrue(ClickPlanner.SORT_ORDER.compare(plan.result().slots().get(slot - 1),
                        plan.result().slots().get(slot)) <= 0, "Out of order at " + slot + " in example " + example);
            }
            for (ItemKey key : variants) {
                long partials = plan.result().slots().stream()
                        .filter(s -> key.equals(s.key()) && s.count() < key.maxCount()).count();
                assertTrue(partials <= 1, "Unconsolidated component variant " + key.identity());
            }
            assertConservedAtEveryClick(plan);
            assertTrue(ClickPlanner.sort(plan.result()).isEmpty());
        }
    }

    @Test
    void everyPrefixOfASortIsAConservedRecoverableCursorState() {
        Plan plan = ClickPlanner.sort(snapshot(EMPTY, stack(COBBLE, 41), stack(APPLE, 12),
                stack(BREAD, 63), stack(APPLE, 63), EMPTY, stack(COBBLE, 56)));
        assertFalse(plan.isEmpty());
        assertTrue(plan.steps().stream().anyMatch(step -> !step.after().cursor().isEmpty()),
                "This test must exercise interruption while the cursor holds real items");
        assertConservedAtEveryClick(plan);
    }

    private static void assertConservedAtEveryClick(Plan plan) {
        Snapshot previous = plan.initial();
        for (Step step : plan.steps()) {
            assertEquals(previous, step.before(), "Each click must use the exact previous authoritative expectation");
            assertEquals(plan.initial().totals(), step.after().totals(), "No click may create or lose an exact component identity");
            assertNotEquals(step.before(), step.after(), "No-op clicks must be omitted to avoid waiting for nonexistent replies");
            assertTrue(step.click().slot() >= 0 && step.click().slot() < plan.initial().slots().size());
            assertTrue(step.click().button() == 0 || step.click().button() == 1);
            for (int slot = 0; slot < step.before().slots().size(); slot++) {
                if (slot != step.click().slot()) {
                    assertEquals(step.before().slots().get(slot), step.after().slots().get(slot),
                            "A pickup packet can change only its addressed slot and the held cursor");
                }
            }
            previous = step.after();
        }
        assertEquals(previous, plan.result());
    }

    private static List<Click> clicks(Plan plan) {
        return plan.steps().stream().map(Step::click).toList();
    }

    private static ItemKey key(String identity, String sortKey, int max) {
        return new ItemKey(identity, sortKey, max);
    }

    private static Stack stack(ItemKey key, int count) {
        return new Stack(key, count);
    }

    private static Snapshot snapshot(Stack cursor, Stack... slots) {
        return new Snapshot(List.of(slots), cursor);
    }
}
