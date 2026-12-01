package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Built-in model solids are the single source for server-side physical shapes. */
public final class DeviceModelGeometry {
    private static final Map<String, List<Box>> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, List<Point3>> LAMP_CACHE = new ConcurrentHashMap<>();

    public record Point3(double x, double y, double z) { }

    record Box(double x1, double y1, double z1, double x2, double y2, double z2) {
        boolean intersects(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            return x1 < maxX && x2 > minX && y1 < maxY && y2 > minY && z1 < maxZ && z2 > minZ;
        }
    }

    private record Point(double y, double z) { }

    private DeviceModelGeometry() { }

    static List<Box> boxes(String name) {
        return CACHE.computeIfAbsent(name, DeviceModelGeometry::load);
    }

    public static List<Point3> indicatorQuad(String name) {
        return LAMP_CACHE.computeIfAbsent(name, DeviceModelGeometry::loadLamp);
    }

    private static List<Point3> loadLamp(String name) {
        String path = "/assets/uk-ticketing-mod/models/block/" + name + ".json";
        try (var stream = DeviceModelGeometry.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing device geometry " + path);
            JsonObject model = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var value : model.getAsJsonArray("elements")) {
                JsonObject element = value.getAsJsonObject();
                if (!element.get("name").getAsString().equals("approach status lamp")) continue;
                var low = element.getAsJsonArray("from");
                var high = element.getAsJsonArray("to");
                double x = low.get(0).getAsDouble(), y = low.get(1).getAsDouble(), z = low.get(2).getAsDouble();
                double X = high.get(0).getAsDouble(), Y = high.get(1).getAsDouble(), Z = high.get(2).getAsDouble();
                List<Point3> corners = y == Y
                        ? List.of(new Point3(x,y,z), new Point3(x,y,Z), new Point3(X,y,Z), new Point3(X,y,z))
                        : List.of(new Point3(x,y,z), new Point3(X,y,z), new Point3(X,Y,z), new Point3(x,Y,z));
                if (!element.has("rotation")) return corners;
                JsonObject rotation = element.getAsJsonObject("rotation");
                if (!rotation.get("axis").getAsString().equals("x")) throw new IllegalStateException("Unsupported lamp rotation");
                var origin = rotation.getAsJsonArray("origin");
                double oy = origin.get(1).getAsDouble(), oz = origin.get(2).getAsDouble();
                double a = Math.toRadians(rotation.get("angle").getAsDouble());
                return corners.stream().map(p -> new Point3(p.x,
                        oy + (p.y-oy)*Math.cos(a) - (p.z-oz)*Math.sin(a),
                        oz + (p.y-oy)*Math.sin(a) + (p.z-oz)*Math.cos(a))).toList();
            }
            throw new IllegalStateException("Missing approach status lamp: " + name);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read indicator geometry " + path, e);
        }
    }

    private static List<Box> load(String name) {
        String path = "/assets/uk-ticketing-mod/models/block/" + name + ".json";
        try (var stream = DeviceModelGeometry.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing device geometry " + path);
            JsonObject model = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            List<Box> result = new ArrayList<>();
            for (JsonElement value : model.getAsJsonArray("elements")) {
                JsonObject element = value.getAsJsonObject();
                JsonArray low = element.getAsJsonArray("from");
                JsonArray high = element.getAsJsonArray("to");
                Box box = new Box(low.get(0).getAsDouble(), low.get(1).getAsDouble(), low.get(2).getAsDouble(),
                        high.get(0).getAsDouble(), high.get(1).getAsDouble(), high.get(2).getAsDouble());
                // Zero-volume decal planes sit immediately on their solid parent.
                if (box.x1 >= box.x2 || box.y1 >= box.y2 || box.z1 >= box.z2) continue;
                if (element.has("rotation")) {
                    result.addAll(slopedBoxes(box, element.getAsJsonObject("rotation")));
                } else {
                    result.add(box);
                }
            }
            if (result.isEmpty()) throw new IllegalStateException("Device geometry has no solids: " + name);
            return List.copyOf(result);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read device geometry " + path, e);
        }
    }

    private static List<Box> slopedBoxes(Box box, JsonObject rotation) {
        if (!rotation.get("axis").getAsString().equals("x") || rotation.has("rescale")) {
            throw new IllegalStateException("Unsupported device shape rotation: " + rotation);
        }
        JsonArray origin = rotation.getAsJsonArray("origin");
        double oy = origin.get(1).getAsDouble(), oz = origin.get(2).getAsDouble();
        double radians = Math.toRadians(rotation.get("angle").getAsDouble());
        double sin = Math.sin(radians), cos = Math.cos(radians);
        List<Point> polygon = new ArrayList<>();
        for (double[] corner : new double[][] {
                {box.y1, box.z1}, {box.y2, box.z1}, {box.y2, box.z2}, {box.y1, box.z2}}) {
            polygon.add(new Point(oy + (corner[0] - oy) * cos - (corner[1] - oz) * sin,
                    oz + (corner[0] - oy) * sin + (corner[1] - oz) * cos));
        }
        double minZ = polygon.stream().mapToDouble(Point::z).min().orElseThrow();
        double maxZ = polygon.stream().mapToDouble(Point::z).max().orElseThrow();
        List<Box> result = new ArrayList<>();
        // Half-pixel conservative slices follow the slope, rather than filling
        // the invisible rectangular space above its passenger-facing edge.
        for (double start = minZ; start < maxZ - 1e-9; start += 0.5) {
            double end = Math.min(start + 0.5, maxZ);
            List<Point> slice = clip(clip(polygon, start, true), end, false);
            if (slice.isEmpty()) continue;
            double minY = slice.stream().mapToDouble(Point::y).min().orElseThrow();
            double maxY = slice.stream().mapToDouble(Point::y).max().orElseThrow();
            if (maxY > minY) result.add(new Box(box.x1, minY, start, box.x2, maxY, end));
        }
        return result;
    }

    private static List<Point> clip(List<Point> polygon, double z, boolean greater) {
        List<Point> result = new ArrayList<>();
        if (polygon.isEmpty()) return result;
        Point previous = polygon.get(polygon.size() - 1);
        boolean previousInside = greater ? previous.z >= z : previous.z <= z;
        for (Point current : polygon) {
            boolean inside = greater ? current.z >= z : current.z <= z;
            if (inside != previousInside) {
                double t = (z - previous.z) / (current.z - previous.z);
                result.add(new Point(previous.y + t * (current.y - previous.y), z));
            }
            if (inside) result.add(current);
            previous = current;
            previousInside = inside;
        }
        return result;
    }
}
