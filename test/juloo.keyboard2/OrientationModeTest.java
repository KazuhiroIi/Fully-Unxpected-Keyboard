package juloo.keyboard2;

import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

/** Tests for landscape fullscreen height calculation and v4 -> v6 config migration. */
public class OrientationModeTest
{
  static final float EPS = 1e-3f;

  @Test
  public void landscape_100_percent_fills_safe_area_4_rows()
  {
    int windowHeight = 1080;
    int insetsTop = 80;
    int insetsBottom = 48;
    int candidatesHeight = 0;
    float marginTop = 9f;
    float marginBottom = 0f;
    float keysHeight = 3.95f;

    float rowHeight = Keyboard2View.computeLandscapeRowHeight(
        windowHeight, insetsTop, insetsBottom, candidatesHeight,
        marginTop, marginBottom, 100, keysHeight);

    int measuredViewHeight = (int)(rowHeight * keysHeight + marginTop + marginBottom + insetsBottom);
    int expectedSafeTotal = windowHeight - insetsTop;
    assertTrue("Keyboard must not overflow into status bar",
        measuredViewHeight <= expectedSafeTotal);
    assertEquals("Keyboard should fill safe area within 1px rounding",
        expectedSafeTotal, measuredViewHeight, 1.0);
  }

  @Test
  public void landscape_100_percent_fills_safe_area_5_rows()
  {
    int windowHeight = 1080;
    int insetsTop = 72;
    int insetsBottom = 48;
    float marginTop = 9f;
    float marginBottom = 0f;
    float keysHeight = 4.95f;

    float rowHeight = Keyboard2View.computeLandscapeRowHeight(
        windowHeight, insetsTop, insetsBottom, 0,
        marginTop, marginBottom, 100, keysHeight);

    int measuredViewHeight = (int)(rowHeight * keysHeight + marginTop + marginBottom + insetsBottom);
    assertTrue(measuredViewHeight <= windowHeight - insetsTop);
    assertEquals(windowHeight - insetsTop, measuredViewHeight, 1.0);
  }

  @Test
  public void landscape_100_percent_accounts_for_candidates_bar()
  {
    int windowHeight = 1080;
    int insetsTop = 80;
    int insetsBottom = 48;
    int candidatesHeight = 120;
    float marginTop = 9f;
    float marginBottom = 0f;
    float keysHeight = 3.95f;

    float rowHeight = Keyboard2View.computeLandscapeRowHeight(
        windowHeight, insetsTop, insetsBottom, candidatesHeight,
        marginTop, marginBottom, 100, keysHeight);

    int measuredViewHeight = (int)(rowHeight * keysHeight + marginTop + marginBottom + insetsBottom);
    int containerHeight = candidatesHeight + measuredViewHeight;
    assertTrue("Candidates + keyboard must not overflow status bar",
        containerHeight <= windowHeight - insetsTop);
    assertEquals(windowHeight - insetsTop, containerHeight, 1.0);
  }

  @Test
  public void landscape_partial_percent_scales_proportionally()
  {
    float full = Keyboard2View.computeLandscapeRowHeight(
        1080, 80, 48, 0, 9f, 0f, 100, 3.95f);
    float half = Keyboard2View.computeLandscapeRowHeight(
        1080, 80, 48, 0, 9f, 0f, 50, 3.95f);
    assertEquals(full * 0.5f, half, EPS);
  }

  @Test
  public void landscape_invalid_or_tiny_bounds_never_fail()
  {
    assertEquals(1f, Keyboard2View.computeLandscapeRowHeight(
        100, 80, 48, 0, 9f, 0f, 100, 3.95f), EPS);
    assertEquals(1f, Keyboard2View.computeLandscapeRowHeight(
        1080, 80, 48, 0, 9f, 0f, 100, 0f), EPS);
  }

  @Test
  public void migrate_v4_updates_poc_landscape_defaults_and_split_layout()
  {
    InMemoryPrefs prefs = new InMemoryPrefs();
    prefs.data.put("version", 4);
    prefs.data.put("keyboard_height_landscape", 50);
    prefs.data.put("keyboard_height_landscape_unfolded", 50);
    prefs.data.put("margin_bottom_landscape", 3);
    prefs.data.put("margin_bottom_landscape_unfolded", 3);

    Config.migrate(prefs);

    assertEquals(6, prefs.getInt("version", 0));
    assertEquals(100, prefs.getInt("keyboard_height_landscape", -1));
    assertEquals(100, prefs.getInt("keyboard_height_landscape_unfolded", -1));
    assertEquals(0, prefs.getInt("margin_bottom_landscape", -1));
    assertEquals(0, prefs.getInt("margin_bottom_landscape_unfolded", -1));
    assertEquals("landscape", prefs.getString("split_layout", null));
  }

  @Test
  public void migrate_v4_preserves_custom_bottom_margin()
  {
    InMemoryPrefs prefs = new InMemoryPrefs();
    prefs.data.put("version", 4);
    prefs.data.put("keyboard_height_landscape", 65);
    prefs.data.put("margin_bottom_landscape", 12);

    Config.migrate(prefs);

    assertEquals(6, prefs.getInt("version", 0));
    assertEquals(100, prefs.getInt("keyboard_height_landscape", -1));
    assertEquals(12, prefs.getInt("margin_bottom_landscape", -1));
    assertEquals("landscape", prefs.getString("split_layout", null));
  }

  @Test
  public void migrate_v5_to_v6_updates_unset_and_never_split_layout()
  {
    InMemoryPrefs unsetPrefs = new InMemoryPrefs();
    unsetPrefs.data.put("version", 5);
    unsetPrefs.data.put("keyboard_height_landscape", 75);
    unsetPrefs.data.put("margin_bottom_landscape", 3);

    Config.migrate(unsetPrefs);

    assertEquals(6, unsetPrefs.getInt("version", 0));
    assertEquals(75, unsetPrefs.getInt("keyboard_height_landscape", -1));
    assertEquals(3, unsetPrefs.getInt("margin_bottom_landscape", -1));
    assertEquals("landscape", unsetPrefs.getString("split_layout", null));

    InMemoryPrefs neverPrefs = new InMemoryPrefs();
    neverPrefs.data.put("version", 5);
    neverPrefs.data.put("split_layout", "never");

    Config.migrate(neverPrefs);

    assertEquals(6, neverPrefs.getInt("version", 0));
    assertEquals("landscape", neverPrefs.getString("split_layout", null));
  }

  @Test
  public void migrate_v5_to_v6_preserves_explicit_wide_split_layout()
  {
    InMemoryPrefs prefs = new InMemoryPrefs();
    prefs.data.put("version", 5);
    prefs.data.put("split_layout", "wide");

    Config.migrate(prefs);

    assertEquals(6, prefs.getInt("version", 0));
    assertEquals("wide", prefs.getString("split_layout", null));
  }

  @Test
  public void migrate_v6_is_noop()
  {
    InMemoryPrefs prefs = new InMemoryPrefs();
    prefs.data.put("version", 6);
    prefs.data.put("keyboard_height_landscape", 75);
    prefs.data.put("margin_bottom_landscape", 3);
    prefs.data.put("split_layout", "never");

    Config.migrate(prefs);

    assertEquals(6, prefs.getInt("version", 0));
    assertEquals(75, prefs.getInt("keyboard_height_landscape", -1));
    assertEquals(3, prefs.getInt("margin_bottom_landscape", -1));
    assertEquals("never", prefs.getString("split_layout", null));
  }

  /** Minimal in-memory SharedPreferences stub for pure JVM unit tests. */
  static final class InMemoryPrefs implements SharedPreferences
  {
    final Map<String, Object> data = new HashMap<String, Object>();

    @Override public Map<String, ?> getAll() { return data; }
    @Override public String getString(String key, String def) {
      Object v = data.get(key);
      return (v instanceof String) ? (String)v : def;
    }
    @Override @SuppressWarnings("unchecked")
    public Set<String> getStringSet(String key, Set<String> def) {
      Object v = data.get(key);
      return (v instanceof Set) ? (Set<String>)v : def;
    }
    @Override public int getInt(String key, int def) {
      Object v = data.get(key);
      return (v instanceof Integer) ? (Integer)v : def;
    }
    @Override public long getLong(String key, long def) {
      Object v = data.get(key);
      return (v instanceof Long) ? (Long)v : def;
    }
    @Override public float getFloat(String key, float def) {
      Object v = data.get(key);
      return (v instanceof Float) ? (Float)v : def;
    }
    @Override public boolean getBoolean(String key, boolean def) {
      Object v = data.get(key);
      return (v instanceof Boolean) ? (Boolean)v : def;
    }
    @Override public boolean contains(String key) { return data.containsKey(key); }
    @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
    @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}

    @Override
    public Editor edit()
    {
      return new Editor() {
        final Map<String, Object> pending = new HashMap<String, Object>();
        boolean clear = false;

        @Override public Editor putString(String k, String v) { pending.put(k, v); return this; }
        @Override public Editor putStringSet(String k, Set<String> v) { pending.put(k, v); return this; }
        @Override public Editor putInt(String k, int v) { pending.put(k, v); return this; }
        @Override public Editor putLong(String k, long v) { pending.put(k, v); return this; }
        @Override public Editor putFloat(String k, float v) { pending.put(k, v); return this; }
        @Override public Editor putBoolean(String k, boolean v) { pending.put(k, v); return this; }
        @Override public Editor remove(String k) { pending.put(k, null); return this; }
        @Override public Editor clear() { clear = true; return this; }
        @Override public boolean commit() { apply(); return true; }
        @Override public void apply() {
          if (clear) data.clear();
          for (Map.Entry<String, Object> e : pending.entrySet()) {
            if (e.getValue() == null) data.remove(e.getKey());
            else data.put(e.getKey(), e.getValue());
          }
        }
      };
    }
  }
}
