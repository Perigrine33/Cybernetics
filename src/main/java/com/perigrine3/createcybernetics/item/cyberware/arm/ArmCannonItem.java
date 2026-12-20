package com.perigrine3.createcybernetics.item.cyberware.arm;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareData;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.common.capabilities.EntityCyberwareData;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.ModMobAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.enchantment.CyberwareEnchantments;
import com.perigrine3.createcybernetics.entity.ModEntities;
import com.perigrine3.createcybernetics.entity.projectile.NuggetProjectile;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.network.payload.ArmCannonFirePayload;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class ArmCannonItem extends Item implements ICyberwareItem {

    public static final int SLOT_COUNT = 4;
    private static final String STACK_ROOT = "cc_arm_cannon";
    private static final String STACK_INV = "inv";

    private static final String PD_ARM_CANNON = "cc_arm_cannon_projectile";
    private static final String PD_LAST_FIRE_TICK = "cc_arm_cannon_last_fire_tick";

    private static final String PD_COOLDOWNS_ROOT = "cc_arm_cannon_cooldowns";

    private static final int TICKS_PER_SECOND = 20;
    private static final int CD_NUGGETS = 10;
    private static final int CD_ARROWS = 2 * TICKS_PER_SECOND;
    private static final int CD_CHARGES = 3 * TICKS_PER_SECOND;
    private static final int CD_FIREWORKS = 5 * TICKS_PER_SECOND;
    private static final int CD_TNT = 5 * TICKS_PER_SECOND;

    private static final int ENERGY_PER_SHOT = 25;

    private final int humanityCost;

    public ArmCannonItem(Properties props, int humanityCost) {
        super(props);
        this.humanityCost = humanityCost;
    }

    @Override
    public int getHumanityCost() {
        return humanityCost;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (Screen.hasShiftDown()) {
            tooltip.add(Component.translatable("tooltip.createcybernetics.humanity", humanityCost).withStyle(ChatFormatting.GOLD));

            tooltip.add(Component.translatable("tooltip.createcybernetics.armupgrades_armcannon.energy").withStyle(ChatFormatting.RED));
        }
    }

    @Override
    public Set<TagKey<Item>> requiresCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return switch (slot) {
            case RLEG -> Set.of(ModTags.Items.RIGHTARM_ITEMS);
            case LLEG -> Set.of(ModTags.Items.LEFTARM_ITEMS);
            default -> Set.of();
        };
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of(CyberwareSlot.LARM, CyberwareSlot.RARM);
    }

    @Override
    public boolean replacesOrgan() {
        return false;
    }

    @Override
    public Set<CyberwareSlot> getReplacedOrgans() {
        return Set.of();
    }

    public static boolean isValidStoredItem(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(ModTags.Items.ARM_CANNON_AMMO);
    }

    @EventBusSubscriber(modid = CreateCybernetics.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class ClientFireTrigger {
        private ClientFireTrigger() {}

        private static long lastSentGameTime = Long.MIN_VALUE;

        @SubscribeEvent
        public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
            Player p = event.getEntity();
            if (p == null) return;
            if (!p.getOffhandItem().isEmpty()) return;
            if (net.minecraft.client.Minecraft.getInstance().screen != null) return;

            long now = p.level().getGameTime();
            if (now == lastSentGameTime) return;
            lastSentGameTime = now;

            PacketDistributor.sendToServer(new ArmCannonFirePayload());
        }

        @SubscribeEvent
        public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
            Player p = event.getEntity();
            if (p == null) return;
            if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
            if (!p.getMainHandItem().isEmpty()) return;
            if (!p.getOffhandItem().isEmpty()) return;
            if (net.minecraft.client.Minecraft.getInstance().screen != null) return;

            long now = p.level().getGameTime();
            if (now == lastSentGameTime) return;
            lastSentGameTime = now;

            PacketDistributor.sendToServer(new ArmCannonFirePayload());
        }
    }

    /* ---------------- STACK STORAGE (CUSTOM_DATA) ---------------- */

    private static CompoundTag getOrCreateRoot(ItemStack cannonStack) {
        CustomData cd = cannonStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag all = cd.copyTag();

        if (!all.contains(STACK_ROOT, Tag.TAG_COMPOUND)) {
            all.put(STACK_ROOT, new CompoundTag());
        }

        return all;
    }

    private static CompoundTag getRootView(ItemStack cannonStack) {
        CustomData cd = cannonStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag all = cd.copyTag();
        return all.contains(STACK_ROOT, Tag.TAG_COMPOUND) ? all.getCompound(STACK_ROOT) : new CompoundTag();
    }

    private static void writeBack(ItemStack cannonStack, CompoundTag all) {
        cannonStack.set(DataComponents.CUSTOM_DATA, CustomData.of(all));
    }

    public static void loadFromInstalledStack(ItemStack cannonStack, HolderLookup.Provider provider, Container intoInv) {
        for (int i = 0; i < SLOT_COUNT; i++) intoInv.setItem(i, ItemStack.EMPTY);
        if (cannonStack == null || cannonStack.isEmpty()) return;

        CompoundTag root = getRootView(cannonStack);
        if (!root.contains(STACK_INV, Tag.TAG_LIST)) return;

        ListTag list = root.getList(STACK_INV, Tag.TAG_COMPOUND);

        for (int i = 0; i < SLOT_COUNT && i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            ItemStack st = ItemStack.parseOptional(provider, c);

            if (st.isEmpty() || !isValidStoredItem(st)) {
                intoInv.setItem(i, ItemStack.EMPTY);
            } else {
                int cap = Math.max(1, st.getMaxStackSize());
                if (st.getCount() > cap) st.setCount(cap);
                intoInv.setItem(i, st);
            }
        }
    }

    public static void saveIntoInstalledStack(ItemStack cannonStack, HolderLookup.Provider provider, Container fromInv) {
        if (cannonStack == null || cannonStack.isEmpty()) return;

        ListTag list = new ListTag();

        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack st = fromInv.getItem(i);

            if (!st.isEmpty() && isValidStoredItem(st)) {
                ItemStack copy = st.copy();
                int cap = Math.max(1, copy.getMaxStackSize());
                if (copy.getCount() > cap) copy.setCount(cap);
                list.add(copy.save(provider));
            } else {
                list.add(new CompoundTag());
            }
        }

        CompoundTag all = getOrCreateRoot(cannonStack);
        CompoundTag root = all.getCompound(STACK_ROOT);
        root.put(STACK_INV, list);
        all.put(STACK_ROOT, root);

        writeBack(cannonStack, all);
    }

    public static void dropAndClearInstalledStack(ServerPlayer sp, HolderLookup.Provider provider, ItemStack cannonStack) {
        if (cannonStack == null || cannonStack.isEmpty()) return;

        SimpleContainer tmp = new SimpleContainer(SLOT_COUNT);
        loadFromInstalledStack(cannonStack, provider, tmp);

        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack st = tmp.getItem(i);
            if (!st.isEmpty()) sp.drop(st, false);
        }

        CustomData cd = cannonStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag all = cd.copyTag();
        all.remove(STACK_ROOT);
        cannonStack.set(DataComponents.CUSTOM_DATA, CustomData.of(all));
    }

    private static void dropAndClearInstalledStack(LivingEntity entity, HolderLookup.Provider provider, ItemStack cannonStack) {
        if (entity == null || cannonStack == null || cannonStack.isEmpty()) return;
        if (!(entity.level() instanceof ServerLevel)) return;

        if (entity instanceof ServerPlayer sp) {
            dropAndClearInstalledStack(sp, provider, cannonStack);
            return;
        }

        SimpleContainer tmp = new SimpleContainer(SLOT_COUNT);
        loadFromInstalledStack(cannonStack, provider, tmp);

        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack st = tmp.getItem(i);
            if (!st.isEmpty()) {
                entity.spawnAtLocation(st);
            }
        }

        CustomData cd = cannonStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag all = cd.copyTag();
        all.remove(STACK_ROOT);
        cannonStack.set(DataComponents.CUSTOM_DATA, CustomData.of(all));
    }

    @Override
    public void onRemoved(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel)) return;

        if (entity instanceof ServerPlayer sp) {
            if (!sp.hasData(ModAttachments.CYBERWARE)) return;

            PlayerCyberwareData data = sp.getData(ModAttachments.CYBERWARE);
            if (data == null) return;

            for (var entry : data.getAll().entrySet()) {
                InstalledLoop:
                {
                    var arr = entry.getValue();
                    if (arr == null) break InstalledLoop;

                    for (int i = 0; i < arr.length; i++) {
                        var inst = arr[i];
                        if (inst == null) continue;

                        ItemStack st = inst.getItem();
                        if (st == null || st.isEmpty()) continue;

                        if (st.getItem() == this) {
                            dropAndClearInstalledStack(sp, sp.level().registryAccess(), st);
                        }
                    }
                }
            }

            data.setDirty();
            sp.syncData(ModAttachments.CYBERWARE);
            return;
        }

        if (!entity.hasData(ModMobAttachments.CYBERENTITY_CYBERWARE)) return;

        EntityCyberwareData data = entity.getData(ModMobAttachments.CYBERENTITY_CYBERWARE);
        if (data == null) return;

        for (var entry : data.getAll().entrySet()) {
            var arr = entry.getValue();
            if (arr == null) continue;

            for (int i = 0; i < arr.length; i++) {
                var inst = arr[i];
                if (inst == null) continue;

                ItemStack st = inst.getItem();
                if (st == null || st.isEmpty()) continue;

                if (st.getItem() == this) {
                    dropAndClearInstalledStack(entity, entity.level().registryAccess(), st);
                }
            }
        }

        data.setDirty();
    }

    /* ---------------- FIRING ---------------- */

    private record CannonRef(CyberwareSlot slot, int index, ItemStack stack) {}

    public static boolean fireLoaded(ServerPlayer sp) {
        if (sp == null) return false;
        if (!sp.getOffhandItem().isEmpty()) return false;

        long now = sp.level().getGameTime();
        CompoundTag pd = sp.getPersistentData();

        if (pd.getLong(PD_LAST_FIRE_TICK) == now) return false;
        pd.putLong(PD_LAST_FIRE_TICK, now);

        if (!sp.hasData(ModAttachments.CYBERWARE)) return false;
        PlayerCyberwareData data = sp.getData(ModAttachments.CYBERWARE);
        if (data == null) return false;

        CannonRef ref = findInstalledArmCannon(data);
        if (ref == null) return false;
        if (!data.isEnabled(ref.slot(), ref.index())) return false;

        ItemStack cannonStack = ref.stack();
        if (cannonStack.isEmpty()) return false;

        int selected = data.getArmCannonSelected();
        if (selected < 0 || selected >= SLOT_COUNT) return false;

        SimpleContainer inv = new SimpleContainer(SLOT_COUNT);
        loadFromInstalledStack(cannonStack, sp.level().registryAccess(), inv);

        ItemStack ammo = inv.getItem(selected);
        if (ammo.isEmpty() || !isValidStoredItem(ammo)) return false;

        int cooldownTicks = CyberwareEnchantments.cooldown(cannonStack, getCooldownTicks(ammo));
        String cooldownKey = getCooldownKey(ammo);
        if (cooldownTicks > 0 && cooldownKey != null) {
            long nextAllowed = getNextAllowedTick(pd, cooldownKey);
            if (now < nextAllowed) {
                return false;
            }
        }

        ItemStack ammoOne = ammo.copyWithCount(1);

        int energyCost = CyberwareEnchantments.activationCost(cannonStack, ENERGY_PER_SHOT);
        if (!data.tryConsumeEnergy(energyCost)) {
            return false;
        }

        boolean fired = spawnAmmoProjectile(sp, ammoOne);

        if (!fired) {
            data.receiveEnergy(sp, energyCost);
            return false;
        }

        if (cooldownTicks > 0 && cooldownKey != null) {
            setNextAllowedTick(pd, cooldownKey, now + cooldownTicks);
        }

        int recycling = Math.min(2, CyberwareEnchantments.customLevel(cannonStack, CyberwareEnchantments.RECYCLING));
        if (recycling == 0 || sp.getRandom().nextFloat() >= 0.10F * recycling) {
            ammo.shrink(1);
        }
        inv.setItem(selected, ammo.isEmpty() ? ItemStack.EMPTY : ammo);

        saveIntoInstalledStack(cannonStack, sp.level().registryAccess(), inv);

        data.setDirty();
        sp.syncData(ModAttachments.CYBERWARE);
        return true;
    }

    private static CannonRef findInstalledArmCannon(ICyberwareData data) {
        for (var entry : data.getAll().entrySet()) {
            CyberwareSlot slot = entry.getKey();
            var arr = entry.getValue();
            if (arr == null) continue;

            for (int i = 0; i < arr.length; i++) {
                var cw = arr[i];
                if (cw == null) continue;

                ItemStack st = cw.getItem();
                if (st == null || st.isEmpty()) continue;

                if (st.getItem() == ModItems.ARMUPGRADES_ARMCANNON.get()) {
                    return new CannonRef(slot, i, st);
                }
            }
        }
        return null;
    }

    public static ItemStack getSelectedAmmoForTrajectoryPreview(Player player) {
        if (player == null) {
            return ItemStack.EMPTY;
        }

        if (!player.hasData(ModAttachments.CYBERWARE)) {
            return ItemStack.EMPTY;
        }

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);

        if (data == null) {
            return ItemStack.EMPTY;
        }

        CannonRef ref = findInstalledArmCannon(data);

        if (ref == null) {
            return ItemStack.EMPTY;
        }

        if (!data.isEnabled(ref.slot(), ref.index())) {
            return ItemStack.EMPTY;
        }

        int selected = data.getArmCannonSelected();

        if (selected < 0 || selected >= SLOT_COUNT) {
            return ItemStack.EMPTY;
        }

        SimpleContainer inventory = new SimpleContainer(SLOT_COUNT);

        loadFromInstalledStack(
                ref.stack(),
                player.level().registryAccess(),
                inventory
        );

        ItemStack ammo = inventory.getItem(selected);

        if (ammo.isEmpty() || !isValidStoredItem(ammo)) {
            return ItemStack.EMPTY;
        }

        return ammo.copyWithCount(1);
    }

    /* ---------------- COOLDOWN HELPERS ---------------- */

    private static int getCooldownTicks(ItemStack ammo) {
        if (ammo == null || ammo.isEmpty()) return 0;
        if (ammo.is(Tags.Items.NUGGETS)) return CD_NUGGETS;
        if (ammo.is(Items.WIND_CHARGE) || ammo.is(Items.FIRE_CHARGE)) return CD_CHARGES;
        if (ammo.getItem() instanceof FireworkRocketItem) return CD_FIREWORKS;
        if (ammo.is(Items.TNT)) return CD_TNT;
        if (ammo.getItem() instanceof ArrowItem) return CD_ARROWS;

        return 0;
    }

    private static String getCooldownKey(ItemStack ammo) {
        if (ammo == null || ammo.isEmpty()) return null;

        if (ammo.is(Tags.Items.NUGGETS)) return "nuggets";
        if (ammo.is(Items.WIND_CHARGE)) return "wind_charge";
        if (ammo.is(Items.FIRE_CHARGE)) return "fire_charge";
        if (ammo.getItem() instanceof FireworkRocketItem) return "firework_rocket";
        if (ammo.is(Items.TNT)) return "tnt";
        if (ammo.getItem() instanceof ArrowItem) return "arrows";

        return null;
    }

    private static long getNextAllowedTick(CompoundTag playerPd, String key) {
        if (playerPd == null || key == null) return Long.MIN_VALUE;
        CompoundTag root = playerPd.getCompound(PD_COOLDOWNS_ROOT);
        return root.getLong(key);
    }

    private static void setNextAllowedTick(CompoundTag playerPd, String key, long tick) {
        if (playerPd == null || key == null) return;
        CompoundTag root = playerPd.getCompound(PD_COOLDOWNS_ROOT);
        root.putLong(key, tick);
        playerPd.put(PD_COOLDOWNS_ROOT, root);
    }

    private static boolean spawnAmmoProjectile(ServerPlayer sp, ItemStack ammoOne) {
        var level = sp.level();
        Vec3 look = sp.getLookAngle().normalize();
        Vec3 start = sp.getEyePosition().add(look.scale(1.0));

        final float genericSpeed = 4.0f;
        final float arrowSpeed = 4.0f;
        final float fireworkSpeed = 2.2f;
        final double tntSpeed = 1.8;
        final float nuggetSpeed = 5.0f;

        final double hurtingProjectileSpeed = 4.0;
        final float inaccuracy = 0.0f;

        if (ammoOne.is(Tags.Items.NUGGETS)) {
            NuggetProjectile bullet = new NuggetProjectile(ModEntities.NUGGET_PROJECTILE.get(), level, sp, ammoOne);
            bullet.setOwner(sp);
            bullet.setPos(start.x, start.y, start.z);
            bullet.shoot(look.x, look.y, look.z, nuggetSpeed, inaccuracy);
            level.addFreshEntity(bullet);

            double range = 64.0;
            Vec3 eye = sp.getEyePosition();
            Vec3 end = eye.add(look.scale(range));

            BlockHitResult blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
            Vec3 cappedEnd = (blockHit.getType() == HitResult.Type.MISS) ? end : blockHit.getLocation();
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level, sp, eye, cappedEnd, sp.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0), e -> e.isPickable() && e != sp);

            if (entityHit != null) {
                Entity target = entityHit.getEntity();
                if (target instanceof LivingEntity living) {
                    float damage = 6.0f;
                    living.hurt(sp.damageSources().playerAttack(sp), damage);
                }
            }

            return true;
        }

        if (ammoOne.is(Items.TNT)) {
            PrimedTnt tnt = new PrimedTnt(level, start.x, start.y, start.z, sp);
            tnt.setFuse(60);
            tnt.setDeltaMovement(look.scale(tntSpeed));
            level.addFreshEntity(tnt);
            return true;
        }
        if (ammoOne.is(Items.FIRE_CHARGE)) {
            Vec3 vel = look.scale(hurtingProjectileSpeed);
            SmallFireball fb = new SmallFireball(level, sp, vel);
            fb.setOwner(sp);
            fb.setPos(start.x, start.y, start.z);
            fb.setDeltaMovement(vel);
            level.addFreshEntity(fb);
            return true;
        }
        if (ammoOne.is(Items.WIND_CHARGE)) {
            Vec3 vel = look.scale(hurtingProjectileSpeed);
            WindCharge wc = new WindCharge(level, start.x, start.y, start.z, vel);
            wc.setOwner(sp);
            wc.setPos(start.x, start.y, start.z);
            wc.setDeltaMovement(vel);
            level.addFreshEntity(wc);
            return true;
        }
        if (ammoOne.getItem() instanceof FireworkRocketItem) {
            FireworkRocketEntity rocket = new FireworkRocketEntity(level, ammoOne, sp, start.x, start.y, start.z, true);
            rocket.setOwner(sp);
            rocket.setPos(start.x, start.y, start.z);
            rocket.shoot(look.x, look.y, look.z, fireworkSpeed, inaccuracy);

            rocket.getPersistentData().putBoolean(PD_ARM_CANNON, true);

            level.addFreshEntity(rocket);
            return true;
        }
        if (ammoOne.getItem() instanceof ProjectileItem projItem) {
            Direction dir = Direction.getNearest(look.x, look.y, look.z);
            Projectile proj = projItem.asProjectile(level, start, ammoOne, dir);
            if (proj == null) return false;

            proj.setOwner(sp);
            proj.setPos(start.x, start.y, start.z);

            float speed = (proj instanceof AbstractArrow) ? arrowSpeed : genericSpeed;
            projItem.shoot(proj, look.x, look.y, look.z, speed, inaccuracy);

            level.addFreshEntity(proj);
            return true;
        }

        return false;
    }

    @EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.GAME)
    public static final class ArmCannonRocketImpactFix {
        private ArmCannonRocketImpactFix() {}

        @SubscribeEvent
        public static void onEntityTick(EntityTickEvent.Post event) {
            Entity e = event.getEntity();
            if (e.level().isClientSide) return;

            if (!(e instanceof FireworkRocketEntity rocket)) return;
            if (rocket.isRemoved()) return;

            CompoundTag pd = rocket.getPersistentData();
            if (!pd.getBoolean(PD_ARM_CANNON)) return;

            Vec3 from = rocket.position();
            Vec3 motion = rocket.getDeltaMovement();
            Vec3 to = from.add(motion);

            BlockHitResult blockHit = rocket.level().clip(new ClipContext(
                    from, to,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    rocket
            ));

            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                    rocket.level(),
                    rocket,
                    from,
                    to,
                    rocket.getBoundingBox().expandTowards(motion).inflate(0.25),
                    hit -> hit.isPickable() && hit != rocket.getOwner()
            );

            boolean hitSomething = (entityHit != null)
                    || (blockHit.getType() != HitResult.Type.MISS)
                    || rocket.horizontalCollision
                    || rocket.verticalCollision;

            if (!hitSomething) return;

            Vec3 at = (entityHit != null) ? entityHit.getLocation()
                    : (blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : rocket.position());

            rocket.setPos(at.x, at.y, at.z);
            rocket.setDeltaMovement(Vec3.ZERO);

            rocket.level().broadcastEntityEvent(rocket, (byte) 17);

            rocket.discard();
        }
    }
}
