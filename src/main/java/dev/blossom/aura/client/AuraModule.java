package dev.blossom.aura.client;

import dev.blossom.aura.combat.CombatPolicy;
import dev.blossom.aura.config.*;
import dev.blossom.aura.multipoint.*;
import dev.blossom.aura.rotation.*;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.item.MaceItem;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;

public final class AuraModule {
  public boolean enabled;
  private final RotationEngine engine = new RotationEngine();
  private final MultiPointManager multipoint = new MultiPointManager();
  private final AimPointResolver aimPointResolver = new AimPointResolver();
  private LivingEntity target;
  private Object world;
  private long tick;
  private RotationResult aim, renderFrom;
  private Vec3 previousPoint;
  private boolean restore;
  private float savedYaw, savedPitch;
  private float returnYaw, returnPitch;
  private boolean hasReturnAnchor;

  public record Frame(
      List<PointData> points,
      Vec3 eye,
      Vec3 selected,
      RotationResult rotation,
      double deltaYaw,
      double deltaPitch,
      List<RotationResult> trail) {}

  private volatile Frame frame;
  private final ArrayDeque<RotationResult> trail = new ArrayDeque<>();

  public Frame frame() {
    return frame;
  }

  public void reset() {
    engine.reset();
    multipoint.reset();
    aimPointResolver.reset();
    target = null;
    hasReturnAnchor = false;
    aim = null;
    renderFrom = null;
    previousPoint = null;
    trail.clear();
    frame = null;
  }

  /** Stop acquiring targets but preserve the last calculated angle for a smooth return. */
  public void disable() {
    enabled = false;
    target = null;
    engine.reset();
    multipoint.reset();
    aimPointResolver.reset();
    renderFrom = null;
    previousPoint = null;
    frame = null;
    trail.clear();
    // returnYaw/returnPitch are updated from the final engine result every movement tick.
    hasReturnAnchor = aim != null || hasReturnAnchor;
    aim = null;
  }

  private static Vec3 vector(Vec3d p) {
    return new Vec3(p.x, p.y, p.z);
  }

  private static Vec3d vector(Vec3 p) {
    return new Vec3d(p.x(), p.y(), p.z());
  }

  public boolean silent(MinecraftClient mc, RotationConfig c) {
    return c.silentAim && mc.options.getPerspective().isFirstPerson();
  }

  private boolean active(MinecraftClient mc) {
    return enabled
        && mc.player != null
        && mc.world != null
        && mc.currentScreen == null
        && !mc.isPaused()
        && mc.player.isAlive()
        && !mc.player.isSpectator()
        && !mc.player.hasVehicle()
        && mc.getCameraEntity() == mc.player;
  }

  public RotationResult visual(MinecraftClient mc, RotationConfig c, float partialTick) {
    if (!active(mc) || silent(mc, c) || frame == null || renderFrom == null) return null;
    return RotationInterpolation.between(renderFrom, aim, partialTick);
  }

  private boolean valid(LivingEntity entity, MinecraftClient mc, RotationConfig c) {
    return entity != null
        && !entity.isRemoved()
        && entity.isAlive()
        && !entity.isSpectator()
        && entity.getEntityWorld() == mc.world
        && entity != mc.player
        && mc.player.getEyePos().distanceTo(entity.getBoundingBox().getCenter()) <= c.range;
  }

  /** Called after player physics, immediately BEFORE vanilla movement packet selection. */
  public void beforeMovement(MinecraftClient mc, RotationConfig c) {
    tick++;
    if (mc.world != world) {
      reset();
      world = mc.world;
    }
    if (mc.player == null || mc.world == null || mc.player.isRemoved()) {
      reset();
      return;
    }
    var player = mc.player;
    if (!enabled) {
      if (hasReturnAnchor && mc.currentScreen == null && !mc.isPaused()) {
        double yawDelta = Angles.error(returnYaw, player.getYaw());
        double pitchDelta = returnPitch - player.getPitch();
        double yawStep = Math.max(-c.rotationV2.returnYawSpeed,
            Math.min(c.rotationV2.returnYawSpeed, yawDelta));
        double pitchStep = Math.max(-c.rotationV2.returnPitchSpeed,
            Math.min(c.rotationV2.returnPitchSpeed, pitchDelta));
        player.setYaw((float) Angles.wrap(player.getYaw() + yawStep));
        player.setPitch((float) Angles.pitch(player.getPitch() + pitchStep));
        if (Math.abs(yawDelta) < .5 && Math.abs(pitchDelta) < .5) hasReturnAnchor = false;
      }
      return;
    }
    if (!active(mc)) {
      reset();
      return;
    }
    // Keep the current target until invalid; two nearby entities cannot alternate every tick.
    if (!valid(target, mc, c)) {
      LivingEntity nearest = null;
      double best = c.range;
      for (var e : mc.world.getEntities())
        if (e instanceof LivingEntity living && valid(living, mc, c)) {
          double distance = player.getEyePos().distanceTo(living.getBoundingBox().getCenter());
          if (distance <= best) {
            best = distance;
            nearest = living;
          }
        }
      // Preserve the last rotation actually produced by the engine, not the pre-aim camera.
      boolean keepAnchor = hasReturnAnchor || aim != null;
      float anchorYaw = aim != null ? (float) aim.yaw() : returnYaw;
      float anchorPitch = aim != null ? (float) aim.pitch() : returnPitch;
      reset();
      target = nearest;
      if (keepAnchor) {
        hasReturnAnchor = true;
        returnYaw = anchorYaw;
        returnPitch = anchorPitch;
      } else if (nearest != null) {
        hasReturnAnchor = true;
        returnYaw = player.getYaw();
        returnPitch = player.getPitch();
      }
    }
    if (target == null) {
      if (hasReturnAnchor) {
        double yawDelta = Angles.error(returnYaw, player.getYaw());
        double pitchDelta = returnPitch - player.getPitch();
        double yawStep = Math.max(-c.rotationV2.returnYawSpeed, Math.min(c.rotationV2.returnYawSpeed, yawDelta));
        double pitchStep = Math.max(-c.rotationV2.returnPitchSpeed, Math.min(c.rotationV2.returnPitchSpeed, pitchDelta));
        player.setYaw((float) Angles.wrap(player.getYaw() + yawStep));
        player.setPitch((float) Angles.pitch(player.getPitch() + pitchStep));
        if (Math.abs(yawDelta) < .5 && Math.abs(pitchDelta) < .5) hasReturnAnchor = false;
      }
      return;
    }
    if (aim == null) aim = new RotationResult(player.getYaw(), player.getPitch());
    Vec3 eye = vector(player.getEyePos());
    Box b = target.getBoundingBox();
    var points =
        multipoint.update(
            new Bounds(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ),
            eye,
            aim.yaw(),
            aim.pitch(),
            tick,
            c.multipoint);
    Bounds bounds = new Bounds(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
    Vec3 selected = aimPointResolver.resolveFromPoints(
        eye,
        bounds,
        target.getStandingEyeHeight(),
        player.getEyePos().distanceTo(target.getBoundingBox().getCenter()),
        target.getUuid(),
        points,
        c.multipoint);
    // Keep the debug overlay honest: highlight the exact point consumed by the rotation engine.
    int selectedIndex = points.stream()
        .min(Comparator.comparingDouble(point -> point.position().distance(selected)))
        .map(PointData::index).orElse(-1);
    points = points.stream()
        .map(point -> new PointData(point.index(), point.position(),
            point.index() == selectedIndex))
        .toList();
    // Feed the visibility state into the optional v2 speed model.
    c.targetVisible = mc.world.raycast(new RaycastContext(
        player.getEyePos(), vector(selected),
        RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player))
        .getType() == HitResult.Type.MISS;
    var desired = Angles.look(eye, selected);
    Vec3 diff = selected.subtract(eye);
    if (previousPoint == null) previousPoint = selected;
    var ctx =
        new RotationContext(
            aim.yaw(),
            aim.pitch(),
            desired.yaw(),
            desired.pitch(),
            renderFrom == null ? aim.yaw() : renderFrom.yaw(),
            renderFrom == null ? aim.pitch() : renderFrom.pitch(),
            frame == null ? 0 : frame.deltaYaw(),
            frame == null ? 0 : frame.deltaPitch(),
            Math.hypot(diff.x(), diff.z()),
            diff.y(),
            vector(b.getCenter()),
            selected,
            previousPoint,
            tick,
            aim,
            1);
    renderFrom = aim;
    aim = engine.step(ctx, c);
    returnYaw = (float) aim.yaw();
    returnPitch = (float) aim.pitch();
    hasReturnAnchor = true;
    trail.addLast(aim);
    while (trail.size() > 120) trail.removeFirst();
    frame =
        new Frame(
            points,
            eye,
            selected,
            aim,
            Angles.error(aim.yaw(), renderFrom.yaw()),
            aim.pitch() - renderFrom.pitch(),
            List.copyOf(trail));
    previousPoint = selected;
    savedYaw = player.getYaw();
    savedPitch = player.getPitch();
    restore = silent(mc, c);
    // Keep the visible branch continuous at +/-180. The engine itself uses canonical angles.
    player.setYaw((float) (savedYaw + Angles.error(aim.yaw(), savedYaw)));
    player.setPitch((float) aim.pitch());
  }

  /** Vanilla has now sent rotation, then attack, then restore first-person view synchronously. */
  public void afterMovement(MinecraftClient mc, RotationConfig c) {
    try {
      if (!active(mc) || frame == null || target == null || mc.interactionManager == null) return;
      var p = mc.player;
      var stack = p.getMainHandStack();
      boolean mace = stack.isOf(Items.MACE);
      boolean weapon =
          c.weaponFilter.accepts(stack.isIn(ItemTags.SWORDS), stack.isIn(ItemTags.AXES), mace);
      Vec3d eye = p.getEyePos(), point = vector(frame.selected());
      double distance = eye.distanceTo(point), cooldown = p.getAttackCooldownProgress(.5f);
      if (!CombatPolicy.ready(
          c, distance, cooldown, aim, Angles.look(vector(eye), frame.selected()), weapon)) return;
      if (!valid(target, mc, c) || !target.isAttackable() || p.isUsingItem()) return;
      // Do not hit through a wall; range is measured to the selected point, not entity feet.
      if (mc.world
              .raycast(
                  new RaycastContext(
                      eye,
                      point,
                      RaycastContext.ShapeType.COLLIDER,
                      RaycastContext.FluidHandling.NONE,
                      p))
              .getType()
          != HitResult.Type.MISS) return;
      var state =
          new CombatPolicy.CriticalState(
              p.fallDistance,
              p.isOnGround(),
              p.isClimbing(),
              p.isTouchingWater(),
              p.isInLava(),
              p.hasStatusEffect(StatusEffects.BLINDNESS),
              p.hasVehicle(),
              p.isSprinting());
      boolean smash = mace && MaceItem.shouldDealAdditionalDamage(p);
      if (!CombatPolicy.criticalGate(c.criticalMode, state, cooldown, smash)) {
        if (c.criticalMode == CriticalMode.ONLY
            && c.autoJump
            && p.isOnGround()
            && !p.isTouchingWater()
            && !p.isInLava()
            && !p.isClimbing()
            && !p.hasVehicle()
            && !p.isSprinting()
            && !p.hasStatusEffect(StatusEffects.BLINDNESS)) p.jump();
        return;
      }
      mc.interactionManager.attackEntity(p, target);
      p.swingHand(Hand.MAIN_HAND);
    } finally {
      if (restore && mc.player != null) {
        mc.player.setYaw(savedYaw);
        mc.player.setPitch(savedPitch);
      }
      restore = false;
    }
  }
}
