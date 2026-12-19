package dev.blossom.aura.config;

/** ANY means any supported weapon, never an empty hand or unrelated item. */
public enum WeaponFilter {
  ANY,
  SWORD,
  AXE,
  MACE;

  public boolean accepts(boolean sword, boolean axe, boolean mace) {
    return switch (this) {
      case ANY -> sword || axe || mace;
      case SWORD -> sword;
      case AXE -> axe;
      case MACE -> mace;
    };
  }
}
