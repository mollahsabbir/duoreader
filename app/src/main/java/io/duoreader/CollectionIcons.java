package io.duoreader;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.drawable.Drawable;
import java.util.IdentityHashMap;

/** Stable collection IDs, thematic picker groups and palette-aware vector art. */
public final class CollectionIcons {
  static final class Symbol {
    final String id, name;
    final int resource;

    Symbol(String id, String name, int resource) {
      this.id = id;
      this.name = name;
      this.resource = resource;
    }
  }

  static final class Group {
    final String id, name;
    final Symbol[] icons;

    Group(String id, String name, Symbol... icons) {
      this.id = id;
      this.name = name;
      this.icons = icons;
    }

    int indexOf(String id) {
      for (int i = 0; i < icons.length; i++) if (icons[i].id.equals(id)) return i;
      return -1;
    }
  }

  static final Symbol DEFAULT_FOLDER = new Symbol("folder", "Folder", R.drawable.ci_folder);
  static final Group[] SETS = {
    new Group(
        "library", "Library",
        DEFAULT_FOLDER,
        new Symbol("bookmark", "Bookmark", R.drawable.ci_bookmark),
        new Symbol("books", "Books", R.drawable.ci_books),
        new Symbol("news-desk", "Newspaper & Glasses", R.drawable.ci_news_desk),
        new Symbol("book", "Open Book", R.drawable.ci_book),
        new Symbol("quill", "Quill", R.drawable.ci_quill),
        new Symbol("scroll", "Scroll", R.drawable.ci_scroll)),
    new Group(
        "adventure", "Adventure & treasure",
        new Symbol("castaway", "Barrel Sailboat", R.drawable.ci_castaway),
        new Symbol("castle", "Castle", R.drawable.ci_castle),
        new Symbol("crown", "Crown", R.drawable.ci_crown),
        new Symbol("gem", "Gem", R.drawable.ci_gem),
        new Symbol("hidden-stair", "Hidden Stair", R.drawable.ci_hidden_stair),
        new Symbol("key", "Key", R.drawable.ci_key),
        new Symbol("lantern", "Lantern", R.drawable.ci_lantern),
        new Symbol("shield", "Shield", R.drawable.ci_shield),
        new Symbol("sword", "Sword", R.drawable.ci_sword),
        new Symbol("chest", "Treasure Chest", R.drawable.ci_chest)),
    new Group(
        "animals", "Animals",
        new Symbol("tall-grass", "Animal Tracks", R.drawable.ci_tall_grass),
        new Symbol("bat", "Bat", R.drawable.ci_bat),
        new Symbol("butterfly", "Butterfly", R.drawable.ci_butterfly),
        new Symbol("cat", "Cat", R.drawable.ci_cat),
        new Symbol("snake", "Coiled Snake", R.drawable.ci_snake),
        new Symbol("fish", "Fish", R.drawable.ci_fish),
        new Symbol("fox", "Fox", R.drawable.ci_fox),
        new Symbol("owl", "Owl", R.drawable.ci_owl),
        new Symbol("paw-print", "Paw Print", R.drawable.ci_paw_print),
        new Symbol("night-roost", "Roosting Bat", R.drawable.ci_night_roost),
        new Symbol("whale-tail", "Whale Tail", R.drawable.ci_whale_tail)),
    new Group(
        "arcade", "Arcade & media",
        new Symbol("arcade-cabinet", "Arcade Cabinet", R.drawable.ci_arcade_cabinet),
        new Symbol("cassette", "Cassette Tape", R.drawable.ci_cassette),
        new Symbol("headphones", "Headphones", R.drawable.ci_headphones),
        new Symbol("joystick", "Joystick", R.drawable.ci_joystick),
        new Symbol("retro-tv", "Retro TV", R.drawable.ci_retro_tv)),
    new Group(
        "everyday", "Everyday objects",
        new Symbol("equal-exchange", "Balance Scales", R.drawable.ci_equal_exchange),
        new Symbol("coffee", "Coffee", R.drawable.ci_coffee),
        new Symbol("heart", "Heart", R.drawable.ci_heart),
        new Symbol("magnifier", "Magnifying Glass", R.drawable.ci_magnifier),
        new Symbol("ramen-break", "Ramen Bowl", R.drawable.ci_ramen_break)),
    new Group(
        "fantasy", "Fantasy & folklore",
        new Symbol("cauldron", "Cauldron", R.drawable.ci_cauldron),
        new Symbol("crystal-ball", "Crystal Ball", R.drawable.ci_crystal_ball),
        new Symbol("dragon-head", "Dragon Head", R.drawable.ci_dragon_head),
        new Symbol("pebble-lift", "Floating Stone", R.drawable.ci_pebble_lift),
        new Symbol("ghost", "Ghost", R.drawable.ci_ghost),
        new Symbol("giant-footfall", "Giant Footprint", R.drawable.ci_giant_footfall),
        new Symbol("potion", "Potion", R.drawable.ci_potion),
        new Symbol("skull", "Skull", R.drawable.ci_skull),
        new Symbol("star-ribbon", "Star Ribbon", R.drawable.ci_star_ribbon),
        new Symbol("witch-hat", "Witch Hat", R.drawable.ci_witch_hat)),
    new Group(
        "heroes", "Heroes & comics",
        new Symbol("comic-burst", "Comic Burst", R.drawable.ci_comic_burst),
        new Symbol("small-rescue", "Kitten Rescue", R.drawable.ci_small_rescue),
        new Symbol("power-up", "Power Fist", R.drawable.ci_power_up),
        new Symbol("rooftop-web", "Rooftop Web", R.drawable.ci_rooftop_web),
        new Symbol("quickstep", "Speed Shoe", R.drawable.ci_quickstep),
        new Symbol("speech-bubble", "Speech Bubble", R.drawable.ci_speech_bubble),
        new Symbol("hero-mask", "Superhero Mask", R.drawable.ci_hero_mask),
        new Symbol("training-boot", "Training Boot", R.drawable.ci_training_boot),
        new Symbol("deflection", "Wrist Guard", R.drawable.ci_deflection)),
    new Group(
        "nature", "Nature",
        new Symbol("wave", "Curling Wave", R.drawable.ci_wave),
        new Symbol("volcano", "Erupting Volcano", R.drawable.ci_volcano),
        new Symbol("flame", "Flame", R.drawable.ci_flame),
        new Symbol("flower", "Flower", R.drawable.ci_flower),
        new Symbol("leaf", "Leaf", R.drawable.ci_leaf),
        new Symbol("mountain", "Mountain", R.drawable.ci_mountain),
        new Symbol("mushroom", "Mushroom", R.drawable.ci_mushroom),
        new Symbol("tree", "Tree", R.drawable.ci_tree)),
    new Group(
        "space", "Space",
        new Symbol("alien", "Alien", R.drawable.ci_alien),
        new Symbol("comet", "Comet", R.drawable.ci_comet),
        new Symbol("planet", "Planet", R.drawable.ci_planet),
        new Symbol("robot", "Robot", R.drawable.ci_robot),
        new Symbol("rocket", "Rocket", R.drawable.ci_rocket),
        new Symbol("satellite", "Satellite", R.drawable.ci_satellite),
        new Symbol("cargo-run", "Space Tug", R.drawable.ci_cargo_run),
        new Symbol("star", "Star", R.drawable.ci_star),
        new Symbol("ufo", "UFO", R.drawable.ci_ufo)),
    new Group(
        "weather", "Weather & sky",
        new Symbol("lightning", "Lightning Bolt", R.drawable.ci_lightning),
        new Symbol("moon", "Moon", R.drawable.ci_moon),
        new Symbol("rain-cloud", "Rain Cloud", R.drawable.ci_rain_cloud),
        new Symbol("rainbow", "Rainbow", R.drawable.ci_rainbow),
        new Symbol("snowflake", "Snowflake", R.drawable.ci_snowflake),
        new Symbol("sun", "Sun", R.drawable.ci_sun),
        new Symbol("tornado", "Tornado", R.drawable.ci_tornado))
  };

  private static final String[] LEGACY_GROUPS = {"library", "adventure", "nature", "space"};
  private static final IdentityHashMap<LibraryTheme, ColorMatrixColorFilter> PALETTES =
      new IdentityHashMap<>();

  static {
    // Vector paths encode foreground in red and detail in green. Keep both readable on each surface.
    for (LibraryTheme theme : LibraryTheme.ALL) {
      int ink = theme.ink;
      float stick = Color.luminance(theme.stick) + .05f, surface = Color.luminance(theme.surface) + .05f;
      int detail = Math.max(stick, surface) / Math.min(stick, surface) >= 4.5 ? theme.stick : theme.accent;
      PALETTES.put(theme, new ColorMatrixColorFilter(new float[] {
        Color.red(ink) / 255f, Color.red(detail) / 255f, 0, 0, 0,
        Color.green(ink) / 255f, Color.green(detail) / 255f, 0, 0, 0,
        Color.blue(ink) / 255f, Color.blue(detail) / 255f, 0, 0, 0,
        0, 0, 0, 1, 0
      }));
    }
  }

  static Symbol find(String id) {
    for (Group group : SETS) {
      int index = group.indexOf(id);
      if (index >= 0) return group.icons[index];
    }
    return DEFAULT_FOLDER;
  }

  public static String valid(String id) {
    return find(id).id;
  }

  static int pickerGroup(SharedPreferences prefs, String savedIcon) {
    if (savedIcon != null) {
      String id = valid(savedIcon);
      for (int i = 0; i < SETS.length; i++) if (SETS[i].indexOf(id) >= 0) return i;
    }
    int legacy = prefs.getInt("iconSet", 0);
    String group = prefs.getString("iconGroup",
        legacy >= 0 && legacy < LEGACY_GROUPS.length ? LEGACY_GROUPS[legacy] : "library");
    for (int i = 0; i < SETS.length; i++) if (SETS[i].id.equals(group)) return i;
    return 0;
  }

  public static Drawable icon(Context context, String id, LibraryTheme theme, int size) {
    Drawable drawable = context.getDrawable(find(id).resource).mutate();
    drawable.setColorFilter(PALETTES.get(theme));
    drawable.setBounds(0, 0, size, size);
    return drawable;
  }
}
