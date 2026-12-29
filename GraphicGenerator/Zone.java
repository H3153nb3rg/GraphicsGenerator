import java.util.*;
import processing.data.*;

/** A soft zone of the prism style. It pulls its surroundings towards warm or cool and towards light or dark. */
public class Zone {
  /** Position relative to the image area, 0..1. */
  public float x, y;
  /** -1 = cool .. 1 = warm. */
  public float warmth;
  /** 0 = shadow .. 1 = light. */
  public float light;
  /** Reach relative to the shorter image side. */
  public float size = 0.17f;

  public Zone(float x, float y, float warmth, float light) {
    this.x = x; this.y = y; this.warmth = warmth; this.light = light;
  }

  /** Zones for a seed: a dark cool corner, a bright area near the middle, a warm counterpart, then a loose mix. */
  static ArrayList<Zone> random(int seed) {
    Random q = new Random(seed * 86028121L + 11);
    q.nextInt();
    ArrayList<Zone> list = new ArrayList<Zone>();
    boolean flipX = q.nextBoolean(), flipY = q.nextBoolean();
    // Jittered 3 x 5 grid
    for (int j = 0; j < 5; j++) for (int i = 0; i < 3; i++) {
      float x = (i + 0.5f + 0.7f * (q.nextFloat() - 0.5f)) / 3, y = (j + 0.5f + 0.7f * (q.nextFloat() - 0.5f)) / 5;
      float across = flipX ? 1 - x : x, down = flipY ? 1 - y : y;
      float warmth = (across - 0.5f) * 1.5f + (down - 0.5f) * 0.9f + (q.nextFloat() - 0.5f) * 1.7f;
      float middle = 1 - 2.2f * (float) Math.hypot(x - 0.5f, (y - 0.42f) * 1.1f);
      float light = 0.34f + 0.42f * middle + 0.28f * (across - 0.5f) + (q.nextFloat() - 0.5f) * 0.6f;
      list.add(new Zone(x, y, Settings.clamp(warmth * 1.5f, -1, 1), Settings.clamp(light, 0.03f, 0.97f)));
    }
    return list;
  }

  JSONObject toJson() {
    JSONObject o = new JSONObject();
    o.setFloat("x", x); o.setFloat("y", y);
    o.setFloat("warmth", warmth); o.setFloat("light", light); o.setFloat("size", size);
    return o;
  }

  static Zone fromJson(JSONObject o) {
    Zone z = new Zone(Settings.clamp(o.getFloat("x", 0.5f), 0, 1), Settings.clamp(o.getFloat("y", 0.5f), 0, 1),
      Settings.clamp(o.getFloat("warmth", 0), -1, 1), Settings.clamp(o.getFloat("light", 0.5f), 0, 1));
    z.size = Settings.clamp(o.getFloat("size", 0.17f), 0.05f, 1);
    return z;
  }
}
