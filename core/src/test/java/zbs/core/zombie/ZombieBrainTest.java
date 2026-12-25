package zbs.core.zombie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import zbs.core.zombie.ZombieBrain.Action;
import zbs.core.zombie.ZombieBrain.Point;
import zbs.core.zombie.ZombieBrain.State;

class ZombieBrainTest {

    private static final Point HOME = new Point(0, 64, 0);

    private static ZombieBrain brain(ZombieSpec.Lunge lunge, ZombieSpec.Scream scream) {
        return new ZombieBrain(new ZombieSpec("z", 20, 3, 0.6, 0.9, 1.2, 24, 0.1, 2.0, 20, 200, 0.25, lunge, scream));
    }

    @Test
    void walksTowardAudibleNoiseAndGivesUpOnArrival() {
        ZombieBrain brain = brain(null, null);
        Point shot = new Point(30, 64, 0);
        assertFalse(brain.hear(0.05, shot, 0));
        assertTrue(brain.hear(0.5, shot, 0));
        var intent = brain.think(HOME, null, 1);
        assertEquals(Action.MOVE, intent.action());
        assertEquals(shot, intent.goal());
        brain.think(new Point(29, 64, 0), null, 50);
        assertEquals(State.IDLE, brain.state());
    }

    @Test
    void quieterNoiseDoesNotDistractFromLouderOne() {
        ZombieBrain brain = brain(null, null);
        brain.hear(0.8, new Point(30, 64, 0), 0);
        assertFalse(brain.hear(0.3, new Point(-30, 64, 0), 5));
        assertEquals(30, brain.think(HOME, null, 6).goal().x());
    }

    @Test
    void forgetsNoiseItCannotReach() {
        ZombieBrain brain = brain(null, null);
        brain.hear(0.8, new Point(30, 64, 0), 0);
        assertEquals(Action.STAND, brain.think(HOME, null, 200).action());
        assertEquals(State.IDLE, brain.state());
    }

    @Test
    void losingSightSendsItToLastSeenPosition() {
        ZombieBrain brain = brain(null, null);
        Point seen = new Point(10, 64, 0);
        brain.think(HOME, seen, 0);
        var intent = brain.think(HOME, null, 10);
        assertEquals(Action.MOVE, intent.action());
        assertEquals(seen, intent.goal());
        assertEquals(1.2, intent.amount());
    }

    @Test
    void noiseIsIgnoredWhileTargetIsVisibleButNotAfterLosingIt() {
        ZombieBrain brain = brain(null, null);
        Point shot = new Point(-20, 64, 0);
        brain.think(HOME, new Point(10, 64, 0), 0);
        assertFalse(brain.hear(0.9, shot, 1));
        brain.think(HOME, null, 4);
        assertTrue(brain.hear(0.3, shot, 5));
        assertEquals(shot, brain.think(HOME, null, 8).goal());
    }

    @Test
    void attacksRespectCooldown() {
        ZombieBrain brain = brain(null, null);
        Point near = new Point(1, 64, 0);
        assertEquals(Action.ATTACK, brain.think(HOME, near, 0).action());
        assertEquals(Action.STAND, brain.think(HOME, near, 19).action());
        assertEquals(Action.ATTACK, brain.think(HOME, near, 20).action());
    }

    @Test
    void lungesOnlyInsideItsBand() {
        ZombieBrain brain = brain(new ZombieSpec.Lunge(3, 6, 60, 0.8), null);
        assertEquals(Action.MOVE, brain.think(HOME, new Point(10, 64, 0), 0).action());
        assertEquals(Action.LUNGE, brain.think(HOME, new Point(5, 64, 0), 1).action());
        assertEquals(Action.MOVE, brain.think(HOME, new Point(5, 64, 0), 30).action());
        assertEquals(Action.LUNGE, brain.think(HOME, new Point(5, 64, 0), 61).action());
    }

    @Test
    void screamsOnceAfterWindupEvenIfTargetHides() {
        ZombieBrain brain = brain(null, new ZombieSpec.Scream(30, 400, 3, "walker", "scream"));
        Point seen = new Point(10, 64, 0);
        assertEquals(Action.WINDUP, brain.think(HOME, seen, 0).action());
        assertEquals(Action.STAND, brain.think(HOME, null, 29).action());
        assertEquals(Action.SCREAM, brain.think(HOME, null, 30).action());
        assertEquals(Action.MOVE, brain.think(HOME, seen, 31).action());
        assertEquals(Action.WINDUP, brain.think(HOME, seen, 400).action());
    }

    @Test
    void budgetsStopAtTheirLimits() {
        SpawnBudget spawn = new SpawnBudget(100, 4, 20);
        assertTrue(spawn.allowsAmbient(99, 3, 19));
        assertFalse(spawn.allowsAmbient(100, 0, 0));
        assertFalse(spawn.allowsAmbient(0, 4, 0));
        assertFalse(spawn.allowsAmbient(0, 0, 20));
        assertTrue(spawn.allowsReinforcement(0, 0));

        PathBudget path = new PathBudget(2);
        assertTrue(path.tryUse());
        assertTrue(path.tryUse());
        assertFalse(path.tryUse());
        path.nextTick();
        assertTrue(path.tryUse());
    }
}
