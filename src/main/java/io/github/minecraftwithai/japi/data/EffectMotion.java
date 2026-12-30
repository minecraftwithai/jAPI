package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * {@code assets/<mod>/particle_motion/<name>.json}: how the particles of an effect are born, move, change and go away.
 * The drawing tools write it, and the sums here are the ones of their preview. Distances are in blocks, times in ticks.
 *
 * @param every    ticks between bursts; 0 for only one burst
 * @param velocity only with the direction GIVEN
 * @param drag     how much of the speed is kept in each tick
 * @param swirl    degrees in each tick, around the line that goes up through the center
 * @param spin     degrees in each tick, of the image itself
 * @param tint     red, green and blue, from 0 to 1, that the image is multiplied by
 */
public record EffectMotion(Shape shape, Vec3 size, int count, int every, Range life, Direction direction, Vec3 velocity,
                           Range speed, double spread, double gravity, double drag, double swirl, Range spin,
                           Curve scale, Curve alpha, List<Curve> tint, Frames frames, int frameTicks, boolean glow,
                           Blend blend) {
    /** What gravity 1 takes from the speed in each tick, as in the game. */
    private static final double GRAVITY = 0.04;
    private static final double MAX = 1000;

    public enum Shape { POINT, SPHERE, RING, BOX, LINE }

    public enum Direction { OUTWARD, INWARD, UP, GIVEN }

    /** Which image a particle shows: all of them along its life, one for ever, or all of them again and again. */
    public enum Frames { AGE, RANDOM, LOOP }

    public enum Blend { CUTOUT, TRANSLUCENT, ADDITIVE }

    public record Range(double from, double to) {
        double pick(RandomSource random) {
            return from + random.nextDouble() * (to - from);
        }
    }

    /** Straight lines between points; {@code at} goes from 0, the birth, to 1, the end. */
    public record Curve(double[] at, double[] values) {
        public double value(double life) {
            int next = 0;
            while (next < at.length && at[next] < life) {
                next++;
            }
            if (next == 0 || next == at.length) {
                return values[next == 0 ? 0 : next - 1];
            }
            return Mth.lerp((life - at[next - 1]) / (at[next] - at[next - 1]), values[next - 1], values[next]);
        }
    }

    public static EffectMotion read(JsonElement json) throws DataException {
        Fields fields = Fields.of(json, "");
        GuiSheet.checkFormat(fields);
        Fields emitter = fields.object("emitter");
        Direction direction = fields.constant("direction", Direction.OUTWARD, Direction.class);
        return new EffectMotion(emitter.constant("shape", Shape.POINT, Shape.class),
                emitter.has("size") ? vector(emitter, "size") : Vec3.ZERO, emitter.integer("count", 8, 1, 500),
                emitter.hasValue("every") ? emitter.integer("every", 0, 1, 72000) : 0,
                range(fields, "lifetime", new Range(15, 25), 1), direction,
                direction == Direction.GIVEN ? vector(fields, "velocity") : Vec3.ZERO,
                range(fields, "speed", new Range(0.02, 0.05), -MAX), fields.number("spread", 0, 0, 180),
                fields.number("gravity", 0, -10, 10), fields.number("drag", 0.98, 0, 1), fields.number("swirl", 0, -90, 90),
                range(fields, "spin", new Range(0, 0), -MAX), curve(fields, "scale", 1, 1), curve(fields, "alpha", 1, 0), tint(fields),
                fields.constant("frames", Frames.AGE, Frames.class), fields.integer("frame_ticks", 2, 1, 72000),
                fields.bool("glow", false), fields.constant("blend", Blend.TRANSLUCENT, Blend.class));
    }

    private static Vec3 vector(Fields fields, String name) throws DataException {
        List<Double> numbers = fields.numbers(name, -MAX, MAX);
        if (numbers.size() != 3) {
            throw new DataException("'" + fields.path(name) + "' must have 3 numbers");
        }
        return new Vec3(numbers.get(0), numbers.get(1), numbers.get(2));
    }

    private static Range range(Fields fields, String name, Range fallback, double min) throws DataException {
        if (!fields.has(name)) {
            return fallback;
        }
        List<Double> numbers = fields.numbers(name, min, 72000);
        if (numbers.size() != 2 || numbers.get(0) > numbers.get(1)) {
            throw new DataException("'" + fields.path(name) + "' must have 2 numbers, the smaller one first");
        }
        return new Range(numbers.get(0), numbers.get(1));
    }

    private static Curve curve(Fields fields, String name, double birth, double end) throws DataException {
        if (!fields.has(name)) {
            return new Curve(new double[] {0, 1}, new double[] {birth, end});
        }
        List<List<JsonElement>> points = fields.pairs(name);
        double[] values = new double[points.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = Fields.number(points.get(i).get(1), fields.path(name), 0, MAX);
        }
        return new Curve(times(fields, name, points), values);
    }

    private static List<Curve> tint(Fields fields) throws DataException {
        List<List<JsonElement>> points = fields.has("tint") ? fields.pairs("tint") : List.of();
        if (points.isEmpty()) {
            return List.of();
        }
        double[] times = times(fields, "tint", points);
        List<Curve> tint = new ArrayList<>();
        for (int shift = 16; shift >= 0; shift -= 8) {
            double[] values = new double[times.length];
            for (int i = 0; i < values.length; i++) {
                values[i] = (Fields.color(points.get(i).get(1), fields.path("tint")) >> shift & 255) / 255.0;
            }
            tint.add(new Curve(times, values));
        }
        return List.copyOf(tint);
    }

    private static double[] times(Fields fields, String name, List<List<JsonElement>> points) throws DataException {
        double[] times = new double[points.size()];
        for (int i = 0; i < times.length; i++) {
            times[i] = Fields.number(points.get(i).get(0), fields.path(name), 0, 1);
            if (i > 0 && times[i] <= times[i - 1]) {
                throw new DataException("'" + fields.path(name) + "' must go from 0, the birth, to 1, the end");
            }
        }
        if (times.length == 0) {
            throw new DataException("'" + fields.path(name) + "' must have at least one point");
        }
        return times;
    }

    // Moving

    /** Where a particle is born, from the center. */
    public Vec3 born(RandomSource random) {
        Vec3 half = size.scale(0.5);
        double turn = random.nextDouble() * 2 * Math.PI;
        return switch (shape) {
            case POINT -> Vec3.ZERO;
            case SPHERE -> anywhere(random).multiply(half);
            case RING -> new Vec3(Math.cos(turn), 0, Math.sin(turn)).multiply(half);
            case BOX -> new Vec3(side(random), side(random), side(random)).multiply(half);
            case LINE -> half.scale(side(random));
        };
    }

    private static double side(RandomSource random) {
        return random.nextDouble() * 2 - 1;
    }

    private static Vec3 anywhere(RandomSource random) {
        double height = side(random);
        double turn = random.nextDouble() * 2 * Math.PI;
        double flat = Math.sqrt(1 - height * height);
        return new Vec3(flat * Math.cos(turn), height, flat * Math.sin(turn));
    }

    /** The speed of a particle that was born there. */
    public Vec3 push(Vec3 born, RandomSource random) {
        Vec3 way = switch (direction) {
            case GIVEN -> velocity.normalize();
            case UP -> new Vec3(0, 1, 0);
            case OUTWARD, INWARD -> {
                Vec3 out = born.lengthSqr() < 1e-12 ? anywhere(random) : born.normalize();
                yield direction == Direction.OUTWARD ? out : out.reverse();
            }
        };
        if (spread > 0) {
            double tilt = Math.toRadians(random.nextDouble() * spread);
            way = way.scale(Math.cos(tilt)).add(way.cross(anywhere(random)).normalize().scale(Math.sin(tilt)));
        }
        return way.scale(direction == Direction.GIVEN ? velocity.length() : speed.pick(random));
    }

    /** The speed with what gravity does to it in a tick. It goes before moving. */
    public Vec3 fall(Vec3 speed) {
        return speed.subtract(0, GRAVITY * gravity, 0);
    }

    /** The speed after moving. */
    public Vec3 slow(Vec3 speed) {
        return turn(speed).scale(drag);
    }

    /** The turn of a tick around the center, of a place or of a speed. */
    public Vec3 turn(Vec3 vector) {
        if (swirl == 0) {
            return vector;
        }
        double cos = Math.cos(Math.toRadians(swirl));
        double sin = Math.sin(Math.toRadians(swirl));
        return new Vec3(cos * vector.x + sin * vector.z, vector.y, cos * vector.z - sin * vector.x);
    }

    /** How long a particle lives. */
    public int pickLife(RandomSource random) {
        return (int) life.from() + random.nextInt((int) life.to() - (int) life.from() + 1);
    }

    public double pickSpin(RandomSource random) {
        return spin.pick(random);
    }

    /**
     * The image a particle shows.
     *
     * @param picked from 0 to 1, always the same for one particle
     */
    public int frame(int age, int lifetime, double picked, int images) {
        return switch (frames) {
            case AGE -> Math.min(age * images / lifetime, images - 1);
            case RANDOM -> Math.min((int) (picked * images), images - 1);
            case LOOP -> age / frameTicks % images;
        };
    }
}
