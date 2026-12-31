package io.github.minecraftwithai.japi.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.minecraftwithai.japi.data.EffectMotion.Blend;
import io.github.minecraftwithai.japi.data.EffectMotion.Frames;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class EffectMotionTest {
    private static final RandomSource RANDOM = RandomSource.create(1);

    private static EffectMotion read(String emitter, String fields) throws DataException {
        return EffectMotion.read(JsonParser.parseString(("{'format': 1, 'emitter': {" + emitter + "}" + fields + "}").replace('\'', '"')));
    }

    private static void near(Vec3 expected, Vec3 actual) {
        assertTrue(expected.distanceTo(actual) < 1e-6, "expected " + expected + ", got " + actual);
    }

    /** The places are the ones that the preview of texture-gen works out for this motion. */
    @Test
    void aParticleMovesAsInThePreview() throws DataException {
        EffectMotion motion = read("'shape': 'point'", ", 'lifetime': [12, 12], 'direction': 'given', 'velocity': [0.1, 0.2, 0.05],"
                + "'gravity': 0.5, 'drag': 0.9, 'swirl': 30");
        Vec3 place = motion.born(RANDOM);
        Vec3 speed = motion.push(place, RANDOM);
        near(Vec3.ZERO, place);
        for (int tick = 1; tick < 12; tick++) {
            speed = motion.fall(speed);
            place = motion.turn(place.add(speed));
            speed = motion.slow(speed);
            switch (tick) {
                case 1 -> near(new Vec3(0.11160254, 0.18, -0.00669873), place);
                case 2 -> near(new Vec3(0.177272413, 0.322, -0.117044827), place);
                case 5 -> near(new Vec3(-0.252268563, 0.556138, -0.382078032), place);
                case 11 -> near(new Vec3(0.422710105, 0.407519735, 0.64022343), place);
                default -> { }
            }
        }
    }

    @Test
    void whatTheToolLeavesEmptyIsAsIfItWereNotThere() throws DataException {
        EffectMotion motion = read("'shape': 'point', 'size': [0, 0, 0], 'count': 3, 'every': null", ", 'velocity': null");
        assertEquals(0, motion.every());
        assertEquals(3, motion.count());
        assertEquals(Blend.TRANSLUCENT, motion.blend());
    }

    @Test
    void eachShapeIsBornInItsPlace() throws DataException {
        for (int i = 0; i < 200; i++) {
            assertEquals(1, read("'shape': 'sphere', 'size': [2, 2, 2]", "").born(RANDOM).length(), 1e-9);
            Vec3 ring = read("'shape': 'ring', 'size': [4, 0, 4]", "").born(RANDOM);
            assertEquals(2, ring.length(), 1e-9);
            assertEquals(0, ring.y);
            Vec3 box = read("'shape': 'box', 'size': [1, 2, 3]", "").born(RANDOM);
            assertTrue(Math.abs(box.x) <= 0.5 && Math.abs(box.y) <= 1 && Math.abs(box.z) <= 1.5);
        }
    }

    @Test
    void theSpreadIsNeverMoreThanAsked() throws DataException {
        EffectMotion motion = read("'shape': 'point'", ", 'direction': 'up', 'speed': [0.5, 0.5], 'spread': 20");
        for (int i = 0; i < 200; i++) {
            Vec3 speed = motion.push(Vec3.ZERO, RANDOM);
            assertEquals(0.5, speed.length(), 1e-9);
            assertTrue(speed.y >= 0.5 * Math.cos(Math.toRadians(20)) - 1e-9);
        }
        near(new Vec3(-0.5, 0, 0), read("'shape': 'ring', 'size': [2, 0, 2]", ", 'direction': 'inward', 'speed': [0.5, 0.5]")
                .push(new Vec3(1, 0, 0), RANDOM));
    }

    @Test
    void theImagesAndTheCurvesFollowTheLife() throws DataException {
        EffectMotion motion = read("'shape': 'point'", ", 'alpha': [[0, 0], [0.5, 1], [1, 0.5]], 'tint': [[0, '#ff0000'], [1, '#0000ff']], 'frames': 'loop', 'frame_ticks': 2");
        assertEquals(0.5, motion.alpha().value(0.25), 1e-9);
        assertEquals(0.5, motion.alpha().value(1), 1e-9);
        assertEquals(1, motion.tint().get(0).value(0), 1e-9);
        assertEquals(0.5, motion.tint().get(2).value(0.5), 1e-9);
        assertEquals(1, motion.frame(8, 20, 0, 3), "loop");
        assertEquals(Frames.AGE, read("'shape': 'point'", "").frames());
        assertEquals(3, read("'shape': 'point'", "").frame(19, 20, 0, 4), "the last one at the end");
        assertEquals(2, read("'shape': 'point'", ", 'frames': 'random'").frame(7, 20, 0.6, 4));
    }

    @Test
    void whatIsWrongIsSaid() {
        for (String[] wrong : new String[][] {
                {", 'lifetime': [20, 10]", "the smaller one first"},
                {", 'lifetime': [0, 10]", "'lifetime'"},
                {", 'direction': 'given'", "'velocity'"},
                {", 'scale': [[0, 1], [0, 2]]", "must go from 0"},
                {", 'alpha': []", "at least one point"},
                {", 'tint': [[0, 'red']]", "such as \"#ffcc00\""}}) {
            String message = assertThrows(DataException.class, () -> read("'shape': 'point'", wrong[0])).getMessage();
            assertTrue(message.contains(wrong[1]), message);
        }
    }
}
