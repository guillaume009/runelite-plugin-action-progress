package com.github.calebwhiting.runelite.plugins.actionprogress.detect;

import com.github.calebwhiting.runelite.api.InventoryManager;
import com.github.calebwhiting.runelite.data.*;
import com.github.calebwhiting.runelite.plugins.actionprogress.Action;
import com.github.calebwhiting.runelite.plugins.actionprogress.ActionUtils;
import com.github.calebwhiting.runelite.plugins.actionprogress.JewellersChiselModifier;
import com.github.calebwhiting.runelite.plugins.actionprogress.Product;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.ScriptEvent;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.eventbus.Subscribe;

import java.util.Arrays;
import java.util.Objects;

import static com.github.calebwhiting.runelite.plugins.actionprogress.Action.*;
import static net.runelite.api.ItemID.*;

/**
 * Detects actions initiated from the chatbox crafting interface (Eg: Fletching, Glassblowing, Leather-work)
 */
@Slf4j
@Singleton
public class ChatboxDetector extends ActionDetector
{

	/**
	 * Indicates how many items are to be created in the crafting dialogue.
	 */
	private static final int VAR_MAKE_AMOUNT = 200;

	private static final int VAR_GRIMSTONE_X_COORD = 2927;
	private static final int VAR_GRIMSTONE_Y_COORD = 10462;
	private static final int VAR_GRIMSTONE_Z_COORD = 0;
	private static final int VAR_SEER_SPIN_X_COORD = 2710;
	private static final int VAR_SEER_SPIN_Y_COORD = 3471;
	private static final int VAR_SEER_SPIN_Z_COORD = 1;

	/**
	 * Indicates the selected product in the crafting dialogue.
	 */
	private static final int VAR_SELECTED_INDEX = 2673;

	private static final int WIDGET_MAKE_PARENT = 270;

	private static final int WIDGET_MAKE_QUESTION = 5;
	private static final int WIDGET_MAKE_SLOT_START = 14;
	private static final int WIDGET_MAKE_SLOT_COUNT = 9;
	private static final int WIDGET_MAKE_SLOT_ITEM = 38;

	private static final int WIDGET_ID_CHATBOX_FIRST_MAKE_BUTTON = 17694734;

	private static final int MAKE_X_SETUP = 2046;
	private static final int MAKE_X_BUTTON_CLICK = 2050;
	private static final int MAKE_X_BUTTON_KEY = 2051;
	private static final int MAKE_X_BUTTON_TRIGGERED = 2052;

	private static final Product[] GRIMSTONE_CANNONBALL_PRODUCTS = {
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, BRONZE_CANNONBALL, new Ingredient[]{new Ingredient(BRONZE_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, BRONZE_CANNONBALL, new Ingredient[]{new Ingredient(BRONZE_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, IRON_CANNONBALL, new Ingredient[]{new Ingredient(IRON_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, IRON_CANNONBALL, new Ingredient[]{new Ingredient(IRON_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, STEEL_CANNONBALL, new Ingredient[]{new Ingredient(STEEL_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, STEEL_CANNONBALL, new Ingredient[]{new Ingredient(STEEL_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, MITHRIL_CANNONBALL, new Ingredient[]{new Ingredient(MITHRIL_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, MITHRIL_CANNONBALL, new Ingredient[]{new Ingredient(MITHRIL_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, ADAMANT_CANNONBALL, new Ingredient[]{new Ingredient(ADAMANTITE_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, ADAMANT_CANNONBALL, new Ingredient[]{new Ingredient(ADAMANTITE_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, RUNE_CANNONBALL, new Ingredient[]{new Ingredient(RUNITE_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, RUNE_CANNONBALL, new Ingredient[]{new Ingredient(RUNITE_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, DRAGON_CANNONBALL, new Ingredient[]{new Ingredient(DRAGON_METAL_SHEET)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS_GRIMSTONE, DRAGON_CANNONBALL, new Ingredient[]{new Ingredient(DRAGON_METAL_SHEET)}, new Ingredient(DOUBLE_AMMO_MOULD)),
	};

	private static final Product[] SEERS_SPIN_DIARY_PRODUCTS = {
			new Product(FLETCH_SEER_SPINNING, BOW_STRING, new Ingredient(FLAX)),
			new Product(FLETCH_SEER_SPINNING, LINEN_YARN, new Ingredient(FLAX)),
			new Product(FLETCH_SEER_SPINNING, HEMP_YARN, new Ingredient(HEMP)),
			new Product(FLETCH_SEER_SPINNING, COTTON_YARN, new Ingredient(COTTON_BOLL)),
			};

	private static final Product[] MULTI_MATERIAL_PRODUCTS = {
			// @formatter:off
            new Product(CRAFT_LEATHER, GREEN_DHIDE_BODY, new Ingredient(GREEN_DRAGON_LEATHER, 3)),
            new Product(CRAFT_LEATHER, GREEN_DHIDE_CHAPS, new Ingredient(GREEN_DRAGON_LEATHER, 2)),
            new Product(CRAFT_LEATHER, BLUE_DHIDE_BODY, new Ingredient(BLUE_DRAGON_LEATHER, 3)),
            new Product(CRAFT_LEATHER, BLUE_DHIDE_CHAPS, new Ingredient(BLUE_DRAGON_LEATHER, 2)),
            new Product(CRAFT_LEATHER, RED_DHIDE_BODY, new Ingredient(RED_DRAGON_LEATHER, 3)),
            new Product(CRAFT_LEATHER, RED_DHIDE_CHAPS, new Ingredient(RED_DRAGON_LEATHER, 2)),
            new Product(CRAFT_LEATHER, BLACK_DHIDE_BODY, new Ingredient(BLACK_DRAGON_LEATHER, 3)),
            new Product(CRAFT_LEATHER, BLACK_DHIDE_CHAPS, new Ingredient(BLACK_DRAGON_LEATHER, 2)),
            new Product(CRAFT_LEATHER, SNAKESKIN_BANDANA, new Ingredient(SNAKESKIN, 5)),
            new Product(CRAFT_LEATHER, SNAKESKIN_BODY, new Ingredient(SNAKESKIN, 15)),
            new Product(CRAFT_LEATHER, SNAKESKIN_BOOTS, new Ingredient(SNAKESKIN, 6)),
            new Product(CRAFT_LEATHER, SNAKESKIN_CHAPS, new Ingredient(SNAKESKIN, 12)),
            new Product(CRAFT_LEATHER, SNAKESKIN_VAMBRACES, new Ingredient(SNAKESKIN, 8)),
            new Product(CRAFT_LEATHER, XERICIAN_HAT, new Ingredient(XERICIAN_FABRIC, 3)),
            new Product(CRAFT_LEATHER, XERICIAN_TOP, new Ingredient(XERICIAN_FABRIC, 5)),
            new Product(CRAFT_LEATHER, XERICIAN_ROBE, new Ingredient(XERICIAN_FABRIC, 4)),
            new Product(CRAFT_LEATHER, XERICIAN_ROBE, new Ingredient(XERICIAN_FABRIC, 4)),
            new Product(CRAFT_LEATHER, LEATHER_GLOVES, new Ingredient(LEATHER)),
            new Product(CRAFT_LEATHER, LEATHER_BOOTS, new Ingredient(LEATHER)),
            new Product(CRAFT_LEATHER, LEATHER_COWL, new Ingredient(LEATHER)),
            new Product(CRAFT_LEATHER, LEATHER_VAMBRACES, new Ingredient(LEATHER)),
            new Product(CRAFT_LEATHER, LEATHER_BODY, new Ingredient(LEATHER)),
            new Product(CRAFT_LEATHER, LEATHER_CHAPS, new Ingredient(LEATHER)),
            new Product(CRAFT_LEATHER, COIF, new Ingredient(LEATHER)),
            new Product(CRAFT_HARD_LEATHER, HARDLEATHER_BODY, new Ingredient(HARD_LEATHER, 1)),
            new Product(CRAFT_BATTLESTAVES, AIR_BATTLESTAFF, new Ingredient(AIR_ORB), new Ingredient(BATTLESTAFF)),
            new Product(CRAFT_BATTLESTAVES, FIRE_BATTLESTAFF, new Ingredient(FIRE_ORB), new Ingredient(BATTLESTAFF)),
            new Product(CRAFT_BATTLESTAVES, EARTH_BATTLESTAFF, new Ingredient(EARTH_ORB), new Ingredient(BATTLESTAFF)),
            new Product(CRAFT_BATTLESTAVES, WATER_BATTLESTAFF, new Ingredient(WATER_ORB), new Ingredient(BATTLESTAFF)),
            new Product(SMELTING, BRONZE_BAR, new Ingredient(TIN_ORE), new Ingredient(COPPER_ORE)),
            new Product(SMELTING, IRON_BAR, new Ingredient(IRON_ORE)),
            new Product(SMELTING, SILVER_BAR, new Ingredient(SILVER_ORE)),
            new Product(SMELTING, STEEL_BAR, new Ingredient(IRON_ORE), new Ingredient(COAL, 2)),
            new Product(SMELTING, GOLD_BAR, new Ingredient(GOLD_ORE)),
            new Product(SMELTING, MITHRIL_BAR, new Ingredient(MITHRIL_ORE), new Ingredient(COAL, 4)),
            new Product(SMELTING, ADAMANTITE_BAR, new Ingredient(ADAMANTITE_ORE), new Ingredient(COAL, 6)),
            new Product(SMELTING, RUNITE_BAR, new Ingredient(RUNITE_ORE), new Ingredient(COAL, 8)),
			new Product(SMELTING_CANNONBALLS, BRONZE_CANNONBALL, new Ingredient[]{new Ingredient(BRONZE_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, BRONZE_CANNONBALL, new Ingredient[]{new Ingredient(BRONZE_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, IRON_CANNONBALL, new Ingredient[]{new Ingredient(IRON_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, IRON_CANNONBALL, new Ingredient[]{new Ingredient(IRON_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, STEEL_CANNONBALL, new Ingredient[]{new Ingredient(STEEL_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, STEEL_CANNONBALL, new Ingredient[]{new Ingredient(STEEL_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, MITHRIL_CANNONBALL, new Ingredient[]{new Ingredient(MITHRIL_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, MITHRIL_CANNONBALL, new Ingredient[]{new Ingredient(MITHRIL_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, ADAMANT_CANNONBALL, new Ingredient[]{new Ingredient(ADAMANTITE_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, ADAMANT_CANNONBALL, new Ingredient[]{new Ingredient(ADAMANTITE_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, RUNE_CANNONBALL, new Ingredient[]{new Ingredient(RUNITE_BAR)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, RUNE_CANNONBALL, new Ingredient[]{new Ingredient(RUNITE_BAR)}, new Ingredient(DOUBLE_AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, DRAGON_CANNONBALL, new Ingredient[]{new Ingredient(DRAGON_METAL_SHEET)}, new Ingredient(AMMO_MOULD)),
			new Product(SMELTING_CANNONBALLS, DRAGON_CANNONBALL, new Ingredient[]{new Ingredient(DRAGON_METAL_SHEET)}, new Ingredient(DOUBLE_AMMO_MOULD)),
            new Product(CRAFT_CUT_GEMS, OPAL, true, new Ingredient(UNCUT_OPAL)),
            new Product(CRAFT_CUT_GEMS, JADE, true, new Ingredient(UNCUT_JADE)),
            new Product(CRAFT_CUT_GEMS, RED_TOPAZ, true, new Ingredient(UNCUT_RED_TOPAZ)),
            new Product(CRAFT_CUT_GEMS, SAPPHIRE, true, new Ingredient(UNCUT_SAPPHIRE)),
            new Product(CRAFT_CUT_GEMS, EMERALD, true, new Ingredient(UNCUT_EMERALD)),
            new Product(CRAFT_CUT_GEMS, RUBY, true, new Ingredient(UNCUT_RUBY)),
            new Product(CRAFT_CUT_GEMS, DIAMOND, true, new Ingredient(UNCUT_DIAMOND)),
            new Product(CRAFT_CUT_GEMS, DRAGONSTONE, true, new Ingredient(UNCUT_DRAGONSTONE)),
            new Product(CRAFT_CUT_GEMS, ONYX, true, new Ingredient(UNCUT_ONYX)),
            new Product(CRAFT_CUT_GEMS, ZENYTE, true, new Ingredient(UNCUT_ZENYTE)),
            new Product(CRAFT_STRING_JEWELLERY, STRUNG_RABBIT_FOOT, new Ingredient(RABBIT_FOOT), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, HOLY_SYMBOL, new Ingredient(UNSTRUNG_SYMBOL), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, UNHOLY_SYMBOL, new Ingredient(UNSTRUNG_EMBLEM), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, OPAL_AMULET, new Ingredient(OPAL_AMULET_U), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, JADE_AMULET, new Ingredient(JADE_AMULET_U), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, SAPPHIRE_AMULET, new Ingredient(SAPPHIRE_AMULET_U), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, TOPAZ_AMULET, new Ingredient(TOPAZ_AMULET_U), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, EMERALD_AMULET, new Ingredient(EMERALD_AMULET_U), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, RUBY_AMULET, new Ingredient(RUBY_AMULET_U), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, GOLD_AMULET, new Ingredient(GOLD_AMULET_U), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, DIAMOND_AMULET, new Ingredient(DIAMOND_AMULET_U), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, DRAGONSTONE_AMULET, new Ingredient(DRAGONSTONE_AMULET_U), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, ONYX_AMULET, new Ingredient(ONYX_AMULET_U), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_STRING_JEWELLERY, ZENYTE_AMULET, new Ingredient(ZENYTE_AMULET_U), new Ingredient(BALL_OF_WOOL)),
            new Product(CRAFT_MOLTEN_GLASS, MOLTEN_GLASS, new Ingredient(BUCKET_OF_SAND), new Ingredient(SODA_ASH)),
            new Product(CRAFT_BLOW_GLASS, BEER_GLASS, new Ingredient(MOLTEN_GLASS)),
            new Product(CRAFT_BLOW_GLASS, EMPTY_CANDLE_LANTERN, new Ingredient(MOLTEN_GLASS)),
            new Product(CRAFT_BLOW_GLASS, EMPTY_OIL_LAMP, new Ingredient(MOLTEN_GLASS)),
            new Product(CRAFT_BLOW_GLASS, VIAL, new Ingredient(MOLTEN_GLASS)),
            new Product(CRAFT_BLOW_GLASS, EMPTY_FISHBOWL, new Ingredient(MOLTEN_GLASS)),
            new Product(CRAFT_BLOW_GLASS, UNPOWERED_ORB, new Ingredient(MOLTEN_GLASS)),
            new Product(CRAFT_BLOW_GLASS, LANTERN_LENS, new Ingredient(MOLTEN_GLASS)),
            new Product(CRAFT_BLOW_GLASS, EMPTY_LIGHT_ORB, new Ingredient(MOLTEN_GLASS)),
			new Product(CRAFT_LOOM, BASKET, new Ingredient(WILLOW_BRANCH, 6)),
			new Product(CRAFT_LOOM, EMPTY_SACK, new Ingredient(JUTE_FIBRE, 4)),
			new Product(CRAFT_LOOM_DRIFT_NET, DRIFT_NET, new Ingredient(JUTE_FIBRE, 2)),
			new Product(CRAFT_LOOM, STRIP_OF_CLOTH, new Ingredient(BALL_OF_WOOL, 4)),
			new Product(CRAFT_LOOM, BOLT_OF_LINEN, new Ingredient(LINEN_YARN, 2)),
			new Product(CRAFT_LOOM, BOLT_OF_CANVAS, new Ingredient(HEMP_YARN, 2)),
			new Product(CRAFT_LOOM, BOLT_OF_COTTON, new Ingredient(COTTON_YARN, 2)),
			new Product(CRAFT_SHIELD, HARD_LEATHER_SHIELD, new Ingredient(GREEN_DRAGON_LEATHER, 2), new Ingredient (MAPLE_SHIELD), new Ingredient(BRONZE_NAILS, 15)),
			new Product(CRAFT_SHIELD, SNAKESKIN_SHIELD, new Ingredient(SNAKESKIN, 2), new Ingredient (WILLOW_SHIELD), new Ingredient(IRON_NAILS, 15)),
			new Product(CRAFT_SHIELD, GREEN_DHIDE_SHIELD, new Ingredient(GREEN_DRAGON_LEATHER, 2), new Ingredient (MAPLE_SHIELD), new Ingredient(STEEL_NAILS, 15)),
			new Product(CRAFT_SHIELD, BLUE_DHIDE_SHIELD, new Ingredient(BLUE_DRAGON_LEATHER, 2), new Ingredient (YEW_SHIELD), new Ingredient(MITHRIL_NAILS, 15)),
			new Product(CRAFT_SHIELD, RED_DHIDE_SHIELD, new Ingredient(RED_DRAGON_LEATHER, 2), new Ingredient (MAGIC_SHIELD), new Ingredient(ADAMANTITE_NAILS, 15)),
			new Product(CRAFT_SHIELD, BLACK_DHIDE_SHIELD, new Ingredient(BLACK_DRAGON_LEATHER, 2), new Ingredient (REDWOOD_SHIELD), new Ingredient(RUNE_NAILS, 15)),
			new Product(FLETCH_CUT_HIKING_STAFF, REDWOOD_HIKING_STAFF, new Ingredient(REDWOOD_LOGS)),
			new Product(FLETCH_CUT_BOW, LONGBOW_U, new Ingredient(LOGS)),
            new Product(FLETCH_CUT_BOW, OAK_LONGBOW_U, new Ingredient(OAK_LOGS)),
            new Product(FLETCH_CUT_BOW, WILLOW_LONGBOW_U, new Ingredient(WILLOW_LOGS)),
            new Product(FLETCH_CUT_BOW, MAPLE_LONGBOW_U, new Ingredient(MAPLE_LOGS)),
            new Product(FLETCH_CUT_BOW, YEW_LONGBOW_U, new Ingredient(YEW_LOGS)),
            new Product(FLETCH_CUT_BOW, MAGIC_LONGBOW_U, new Ingredient(MAGIC_LOGS)),
            new Product(FLETCH_CUT_BOW, SHORTBOW_U, new Ingredient(LOGS)),
            new Product(FLETCH_CUT_BOW, OAK_SHORTBOW_U, new Ingredient(OAK_LOGS)),
            new Product(FLETCH_CUT_BOW, WILLOW_SHORTBOW_U, new Ingredient(WILLOW_LOGS)),
            new Product(FLETCH_CUT_BOW, MAPLE_SHORTBOW_U, new Ingredient(MAPLE_LOGS)),
            new Product(FLETCH_CUT_BOW, YEW_SHORTBOW_U, new Ingredient(YEW_LOGS)),
            new Product(FLETCH_CUT_BOW, MAGIC_SHORTBOW_U, new Ingredient(MAGIC_LOGS)),
			new Product(FLETCH_STRING_BOW, LONGBOW, new Ingredient[]{new Ingredient(LONGBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, LONGBOW, new Ingredient(LONGBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_STRING_BOW, OAK_LONGBOW, new Ingredient[]{new Ingredient(OAK_LONGBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, OAK_LONGBOW, new Ingredient(OAK_LONGBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_STRING_BOW, WILLOW_LONGBOW, new Ingredient[]{new Ingredient(WILLOW_LONGBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, WILLOW_LONGBOW, new Ingredient(WILLOW_LONGBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_STRING_BOW, MAPLE_LONGBOW, new Ingredient[]{new Ingredient(MAPLE_LONGBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, MAPLE_LONGBOW, new Ingredient(MAPLE_LONGBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_STRING_BOW, YEW_LONGBOW, new Ingredient[]{new Ingredient(YEW_LONGBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, YEW_LONGBOW, new Ingredient(YEW_LONGBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_STRING_BOW, MAGIC_LONGBOW, new Ingredient[]{new Ingredient(MAGIC_LONGBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, MAGIC_LONGBOW, new Ingredient(MAGIC_LONGBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_STRING_BOW, SHORTBOW, new Ingredient[]{new Ingredient(SHORTBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, SHORTBOW, new Ingredient(SHORTBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_STRING_BOW, OAK_SHORTBOW, new Ingredient[]{new Ingredient(OAK_SHORTBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, OAK_SHORTBOW, new Ingredient(OAK_SHORTBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_STRING_BOW, WILLOW_SHORTBOW, new Ingredient[]{new Ingredient(WILLOW_SHORTBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, WILLOW_SHORTBOW, new Ingredient(WILLOW_SHORTBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_STRING_BOW, MAPLE_SHORTBOW, new Ingredient[]{new Ingredient(MAPLE_SHORTBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, MAPLE_SHORTBOW, new Ingredient(MAPLE_SHORTBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_STRING_BOW, YEW_SHORTBOW, new Ingredient[]{new Ingredient(YEW_SHORTBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, YEW_SHORTBOW, new Ingredient(YEW_SHORTBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_STRING_BOW, MAGIC_SHORTBOW, new Ingredient[]{new Ingredient(MAGIC_SHORTBOW_U)}, new Ingredient(BOW_STRING_SPOOL)),
            new Product(FLETCH_STRING_BOW, MAGIC_SHORTBOW, new Ingredient(MAGIC_SHORTBOW_U), new Ingredient(BOW_STRING)),
			new Product(FLETCH_SPINNING, BOW_STRING, new Ingredient(FLAX)),
			new Product(FLETCH_SPINNING, LINEN_YARN, new Ingredient(FLAX)),
			new Product(FLETCH_SPINNING, HEMP_YARN, new Ingredient(HEMP)),
			new Product(FLETCH_SPINNING, COTTON_YARN, new Ingredient(COTTON_BOLL)),
			new Product(FLETCH_SHIELD, OAK_SHIELD, new Ingredient(OAK_LOGS, 2)),
			new Product(FLETCH_SHIELD, WILLOW_SHIELD, new Ingredient(WILLOW_LOGS, 2)),
			new Product(FLETCH_SHIELD, MAPLE_SHIELD, new Ingredient(MAPLE_LOGS, 2)),
			new Product(FLETCH_SHIELD, YEW_SHIELD, new Ingredient(YEW_LOGS, 2)),
			new Product(FLETCH_SHIELD, MAGIC_SHIELD, new Ingredient(MAGIC_LOGS, 2)),
			new Product(FLETCH_SHIELD, REDWOOD_SHIELD, new Ingredient(REDWOOD_LOGS, 2)),
			new Product(FLETCH_CUT_CROSSBOW, WOODEN_STOCK, new Ingredient(LOGS)),
			new Product(FLETCH_CUT_CROSSBOW, OAK_STOCK, new Ingredient(OAK_LOGS)),
			new Product(FLETCH_CUT_CROSSBOW, WILLOW_STOCK, new Ingredient(WILLOW_LOGS)),
			new Product(FLETCH_CUT_CROSSBOW, TEAK_STOCK, new Ingredient(TEAK_LOGS)),
			new Product(FLETCH_CUT_CROSSBOW, MAPLE_STOCK, new Ingredient(MAPLE_LOGS)),
			new Product(FLETCH_CUT_CROSSBOW, MAHOGANY_STOCK, new Ingredient(MAHOGANY_LOGS)),
			new Product(FLETCH_CUT_CROSSBOW, YEW_STOCK, new Ingredient(YEW_LOGS)),
			new Product(FLETCH_CUT_CROSSBOW, MAGIC_STOCK, new Ingredient(MAGIC_LOGS)),
			new Product(FLETCH_ATTACH_CROSSBOW, BRONZE_CROSSBOW_U, new Ingredient(WOODEN_STOCK), new Ingredient(BRONZE_LIMBS)),
			new Product(FLETCH_ATTACH_CROSSBOW, BLURITE_CROSSBOW_U, new Ingredient(OAK_STOCK), new Ingredient(BLURITE_LIMBS)),
			new Product(FLETCH_ATTACH_CROSSBOW, IRON_CROSSBOW_U, new Ingredient(WILLOW_STOCK), new Ingredient(IRON_LIMBS)),
			new Product(FLETCH_ATTACH_CROSSBOW, STEEL_CROSSBOW_U, new Ingredient(TEAK_STOCK), new Ingredient(STEEL_LIMBS)),
			new Product(FLETCH_ATTACH_CROSSBOW, MITHRIL_CROSSBOW_U, new Ingredient(MAPLE_STOCK), new Ingredient(MITHRIL_LIMBS)),
			new Product(FLETCH_ATTACH_CROSSBOW, ADAMANT_CROSSBOW_U, new Ingredient(MAHOGANY_STOCK), new Ingredient(ADAMANTITE_LIMBS)),
			new Product(FLETCH_ATTACH_CROSSBOW, RUNITE_CROSSBOW_U, new Ingredient(YEW_STOCK), new Ingredient(RUNITE_LIMBS)),
			new Product(FLETCH_ATTACH_CROSSBOW, DRAGON_CROSSBOW_U, new Ingredient(MAGIC_STOCK), new Ingredient(DRAGON_LIMBS)),
			new Product(FLETCH_STRING_CROSSBOW, BRONZE_CROSSBOW, new Ingredient(BRONZE_CROSSBOW_U), new Ingredient(CROSSBOW_STRING)),
			new Product(FLETCH_STRING_CROSSBOW, BLURITE_CROSSBOW, new Ingredient(BLURITE_CROSSBOW_U), new Ingredient(CROSSBOW_STRING)),
			new Product(FLETCH_STRING_CROSSBOW, IRON_CROSSBOW, new Ingredient(IRON_CROSSBOW_U), new Ingredient(CROSSBOW_STRING)),
			new Product(FLETCH_STRING_CROSSBOW, STEEL_CROSSBOW, new Ingredient(STEEL_CROSSBOW_U), new Ingredient(CROSSBOW_STRING)),
			new Product(FLETCH_STRING_CROSSBOW, MITHRIL_CROSSBOW, new Ingredient(MITHRIL_CROSSBOW_U), new Ingredient(CROSSBOW_STRING)),
			new Product(FLETCH_STRING_CROSSBOW, ADAMANT_CROSSBOW,new Ingredient(ADAMANT_CROSSBOW_U), new Ingredient(CROSSBOW_STRING)),
			new Product(FLETCH_STRING_CROSSBOW, RUNE_CROSSBOW, new Ingredient(RUNITE_CROSSBOW_U), new Ingredient(CROSSBOW_STRING)),
			new Product(FLETCH_STRING_CROSSBOW, DRAGON_CROSSBOW, new Ingredient(DRAGON_CROSSBOW_U), new Ingredient(CROSSBOW_STRING)),
			new Product(FLETCH_ATTACH_TIPS, DIAMOND_DRAGON_BOLTS, new Ingredient(DRAGON_BOLTS, 10), new Ingredient(DIAMOND_BOLT_TIPS, 10)),
			new Product(FLETCH_ATTACH_TIPS, DRAGONSTONE_DRAGON_BOLTS, new Ingredient(DRAGON_BOLTS, 10), new Ingredient(DIAMOND_BOLT_TIPS, 10)),
			new Product(FLETCH_ATTACH_TIPS, EMERALD_DRAGON_BOLTS, new Ingredient(DRAGON_BOLTS, 10), new Ingredient(DIAMOND_BOLT_TIPS, 10)),
			new Product(FLETCH_ATTACH_TIPS, JADE_DRAGON_BOLTS, new Ingredient(DRAGON_BOLTS, 10), new Ingredient(DIAMOND_BOLT_TIPS, 10)),
			new Product(FLETCH_ATTACH_TIPS, ONYX_DRAGON_BOLTS, new Ingredient(DRAGON_BOLTS, 10), new Ingredient(DIAMOND_BOLT_TIPS, 10)),
			new Product(FLETCH_ATTACH_TIPS, OPAL_DRAGON_BOLTS, new Ingredient(DRAGON_BOLTS, 10), new Ingredient(DIAMOND_BOLT_TIPS, 10)),
			new Product(FLETCH_ATTACH_TIPS, PEARL_DRAGON_BOLTS, new Ingredient(DRAGON_BOLTS, 10), new Ingredient(DIAMOND_BOLT_TIPS, 10)),
			new Product(FLETCH_ATTACH_TIPS, RUBY_DRAGON_BOLTS, new Ingredient(DRAGON_BOLTS, 10), new Ingredient(DIAMOND_BOLT_TIPS, 10)),
			new Product(FLETCH_ATTACH_TIPS, SAPPHIRE_DRAGON_BOLTS, new Ingredient(DRAGON_BOLTS, 10), new Ingredient(DIAMOND_BOLT_TIPS, 10)),
			new Product(FLETCH_ATTACH_TIPS, TOPAZ_DRAGON_BOLTS, new Ingredient(DRAGON_BOLTS, 10), new Ingredient(DIAMOND_BOLT_TIPS, 10)),
			new Product(FLETCH_DART, BRONZE_DART, new Ingredient(BRONZE_DART_TIP, 10), new Ingredient(FEATHER, 10)),
			new Product(FLETCH_DART, IRON_DART, new Ingredient(IRON_DART_TIP, 10), new Ingredient(FEATHER, 10)),
			new Product(FLETCH_DART, STEEL_DART, new Ingredient(STEEL_DART_TIP, 10), new Ingredient(FEATHER, 10)),
			new Product(FLETCH_DART, MITHRIL_DART, new Ingredient(MITHRIL_DART_TIP, 10), new Ingredient(FEATHER, 10)),
			new Product(FLETCH_DART, ADAMANT_DART, new Ingredient(ADAMANT_DART_TIP, 10), new Ingredient(FEATHER, 10)),
			new Product(FLETCH_DART, RUNE_DART, new Ingredient(RUNE_DART_TIP, 10), new Ingredient(FEATHER, 10)),
			new Product(FLETCH_DART, AMETHYST_DART, new Ingredient(AMETHYST_DART_TIP, 10), new Ingredient(FEATHER, 10)),
			new Product(FLETCH_DART, DRAGON_DART, new Ingredient(DRAGON_DART_TIP, 10), new Ingredient(FEATHER, 10)),
			new Product(FLETCH_ATTACH, OPAL_BOLTS, new Ingredient(BRONZE_BOLTS,10) , new Ingredient(OPAL_BOLT_TIPS,10)),
			new Product(FLETCH_ATTACH, JADE_BOLTS, new Ingredient(BLURITE_BOLTS,10) , new Ingredient(JADE_BOLT_TIPS,10)),
			new Product(FLETCH_ATTACH, PEARL_BOLTS, new Ingredient(IRON_BOLTS,10) , new Ingredient(PEARL_BOLT_TIPS,10)),
			new Product(FLETCH_ATTACH, TOPAZ_BOLTS, new Ingredient(STEEL_BOLTS,10) , new Ingredient(TOPAZ_BOLT_TIPS,10)),
			new Product(FLETCH_ATTACH, BARBED_BOLTS, new Ingredient(BRONZE_BOLTS, 1) , new Ingredient(BARB_BOLTTIPS,1)),
			new Product(FLETCH_ATTACH, SAPPHIRE_BOLTS, new Ingredient(MITHRIL_BOLTS,10) , new Ingredient(SAPPHIRE_BOLT_TIPS,10)),
			new Product(FLETCH_ATTACH, EMERALD_BOLTS, new Ingredient(MITHRIL_BOLTS,10) , new Ingredient(EMERALD_BOLT_TIPS,10)),
			new Product(FLETCH_ATTACH, RUBY_BOLTS, new Ingredient(ADAMANT_BOLTS,10) , new Ingredient(RUBY_BOLT_TIPS,10)),
			new Product(FLETCH_ATTACH, DIAMOND_BOLTS, new Ingredient(ADAMANT_BOLTS,10) , new Ingredient(DIAMOND_BOLT_TIPS,10)),
			new Product(FLETCH_ATTACH, DRAGONSTONE_BOLTS, new Ingredient(RUNITE_BOLTS,10) , new Ingredient(DRAGONSTONE_BOLT_TIPS,10)),
			new Product(FLETCH_ATTACH, ONYX_BOLTS, new Ingredient(RUNITE_BOLTS,10) , new Ingredient(ONYX_BOLT_TIPS,10)),
			new Product(FLETCH_CHISEL_ASCENSION, ItemID.ASCENSION_BOLTS, new Ingredient(ItemID.ASCENSION_SHARDS)),
			new Product(FLETCH_ATTACH_TIPS, ItemID.ASCENSION_BOLTS_DIAMOND_UNENCHANTED, new Ingredient(ItemID.ASCENSION_BOLTS, 10), new Ingredient(DIAMOND_BOLT_TIPS, 10)),
			new Product(FLETCH_ATTACH_TIPS, ItemID.ASCENSION_BOLTS_ONYX_UNENCHANTED, new Ingredient(ItemID.ASCENSION_BOLTS, 10), new Ingredient(ONYX_BOLT_TIPS, 10)),
			new Product(FLETCH_ATTACH_3T, KEBBIT_BOLTS, new Ingredient(KEBBIT_SPIKE)),
			new Product(FLETCH_ATTACH_3T, LONG_KEBBIT_BOLTS, new Ingredient(LONG_KEBBIT_SPIKE)),
			new Product(FLETCH_ATTACH_3T, SUNLIGHT_ANTLER_BOLTS, new Ingredient(SUNLIGHT_ANTLER)),
			new Product(FLETCH_ATTACH_3T, MOONLIGHT_ANTLER_BOLTS, new Ingredient(MOONLIGHT_ANTLER)),
			new Product(FARM_ULTRA_COMPOST, ULTRACOMPOST, new Ingredient(VOLCANIC_ASH,2), new Ingredient(SUPERCOMPOST)),
			new Product(CHURNING_CREAM, POT_OF_CREAM, new Ingredient(BUCKET_OF_MILK)),
			new Product(CHURNING_CREAM, POT_OF_CREAM, new Ingredient(BOTTOMLESS_MILK_BUCKET,1,false)),
			new Product(CHURNING_BUTTER_WITH_MILK, PAT_OF_BUTTER, new Ingredient(BUCKET_OF_MILK)),
			new Product(CHURNING_BUTTER_WITH_CREAM, PAT_OF_BUTTER, new Ingredient(POT_OF_CREAM)),
			new Product(CHURNING_BUTTER_WITH_MILK, PAT_OF_BUTTER, new Ingredient(BOTTOMLESS_MILK_BUCKET,1,false)),
			new Product(CHURNING_CHEESE_WITH_MILK, CHEESE, new Ingredient(BUCKET_OF_MILK)),
			new Product(CHURNING_CHEESE_WITH_CREAM, CHEESE, new Ingredient(POT_OF_CREAM)),
			new Product(CHURNING_CHEESE_WITH_BUTTER, CHEESE, new Ingredient(PAT_OF_BUTTER)),
			new Product(CHURNING_CHEESE_WITH_GARLIC, CHEESE, new Ingredient(PAT_OF_NOT_GARLIC_BUTTER)),
			new Product(CHURNING_CHEESE_WITH_MILK, CHEESE, new Ingredient(BOTTOMLESS_MILK_BUCKET,1,false)),
			new Product(WETTING_CLAY, SOFT_CLAY, new Ingredient(CLAY), new Ingredient(BUCKET_OF_WATER)),
			new Product(WETTING_CLAY, SOFT_CLAY, new Ingredient(CLAY), new Ingredient(BOWL_OF_WATER)),
			new Product(WETTING_CLAY, SOFT_CLAY, new Ingredient(CLAY), new Ingredient(JUG_OF_WATER)),
			new Product(WETTING_CLAY, SOFT_CLAY, new Ingredient(CLAY), new Ingredient(VIAL_OF_WATER)),
			new Product(CONSTRUCTION_HULL, WOODEN_HULL_PARTS, new Ingredient(PLANK,5)),
			new Product(CONSTRUCTION_HULL, OAK_HULL_PARTS, new Ingredient(OAK_PLANK,5)),
			new Product(CONSTRUCTION_HULL, TEAK_HULL_PARTS, new Ingredient(TEAK_PLANK,5)),
			new Product(CONSTRUCTION_HULL, MAHOGANY_HULL_PARTS, new Ingredient(MAHOGANY_PLANK,5)),
			new Product(CONSTRUCTION_HULL, CAMPHOR_HULL_PARTS, new Ingredient(CAMPHOR_PLANK,5)),
			new Product(CONSTRUCTION_HULL, IRONWOOD_HULL_PARTS, new Ingredient(IRONWOOD_PLANK,5)),
			new Product(CONSTRUCTION_HULL, ROSEWOOD_HULL_PARTS, new Ingredient(ROSEWOOD_PLANK,5)),

			new Product(CONSTRUCTION_HULL_LARGE, LARGE_WOODEN_HULL_PARTS, new Ingredient(WOODEN_HULL_PARTS,5)),
			new Product(CONSTRUCTION_HULL_LARGE, LARGE_OAK_HULL_PARTS, new Ingredient(OAK_HULL_PARTS,5)),
			new Product(CONSTRUCTION_HULL_LARGE, LARGE_TEAK_HULL_PARTS, new Ingredient(TEAK_HULL_PARTS,5)),
			new Product(CONSTRUCTION_HULL_LARGE, LARGE_MAHOGANY_HULL_PARTS, new Ingredient(MAHOGANY_HULL_PARTS,5)),
			new Product(CONSTRUCTION_HULL_LARGE, LARGE_CAMPHOR_HULL_PARTS, new Ingredient(CAMPHOR_HULL_PARTS,5)),
			new Product(CONSTRUCTION_HULL_LARGE, LARGE_IRONWOOD_HULL_PARTS, new Ingredient(IRONWOOD_HULL_PARTS,5)),
			new Product(CONSTRUCTION_HULL_LARGE, LARGE_ROSEWOOD_HULL_PARTS, new Ingredient(ROSEWOOD_HULL_PARTS,5)),

			new Product(CONSTRUCTION_REPAIR_KIT, REPAIR_KIT, new Ingredient(PLANK,2),new Ingredient(BRONZE_NAILS,10), new Ingredient(SWAMP_PASTE,5)),
			new Product(CONSTRUCTION_REPAIR_KIT, OAK_REPAIR_KIT, new Ingredient(OAK_PLANK,2),new Ingredient(IRON_NAILS,10), new Ingredient(SWAMP_PASTE,5)),
			new Product(CONSTRUCTION_REPAIR_KIT, TEAK_REPAIR_KIT, new Ingredient(TEAK_PLANK,2),new Ingredient(STEEL_NAILS,10), new Ingredient(SWAMP_PASTE,5)),
			new Product(CONSTRUCTION_REPAIR_KIT, MAHOGANY_REPAIR_KIT, new Ingredient(MAHOGANY_PLANK,2),new Ingredient(MITHRIL_NAILS,10), new Ingredient(SWAMP_PASTE,5)),
			new Product(CONSTRUCTION_REPAIR_KIT, CAMPHOR_REPAIR_KIT, new Ingredient(CAMPHOR_PLANK,2),new Ingredient(ADAMANTITE_NAILS,10), new Ingredient(SWAMP_PASTE,5)),
			new Product(CONSTRUCTION_REPAIR_KIT, IRONWOOD_REPAIR_KIT, new Ingredient(IRONWOOD_PLANK),new Ingredient(RUNE_NAILS,10), new Ingredient(SWAMP_PASTE,5)),
			new Product(CONSTRUCTION_REPAIR_KIT, ROSEWOOD_REPAIR_KIT, new Ingredient(ROSEWOOD_PLANK,1),new Ingredient(DRAGON_NAILS,5), new Ingredient(SWAMP_PASTE,5)),
			
			new Product(CHAINSHOT_CANNONBALL, BRONZE_CHAINSHOT_CANNONBALL, new Ingredient(BRONZE_CANNONBALL, 2), new Ingredient(CHAIN, 1)),
			new Product(CHAINSHOT_CANNONBALL, IRON_CHAINSHOT_CANNONBALL, new Ingredient(IRON_CANNONBALL, 2), new Ingredient(CHAIN, 1)),
			new Product(CHAINSHOT_CANNONBALL, STEEL_CHAINSHOT_CANNONBALL, new Ingredient(STEEL_CANNONBALL, 2), new Ingredient(CHAIN, 1)),
			new Product(CHAINSHOT_CANNONBALL, MITHRIL_CHAINSHOT_CANNONBALL, new Ingredient(MITHRIL_CANNONBALL, 2), new Ingredient(CHAIN, 1)),
			new Product(CHAINSHOT_CANNONBALL, ADAMANT_CHAINSHOT_CANNONBALL, new Ingredient(ADAMANT_CANNONBALL, 2), new Ingredient(CHAIN, 1)),
			new Product(CHAINSHOT_CANNONBALL, RUNE_CHAINSHOT_CANNONBALL, new Ingredient(RUNE_CANNONBALL, 2), new Ingredient(CHAIN, 1)),

			new Product(INCENDIARY_CANNONBALL, BRONZE_INCENDIARY_CANNONBALL, new Ingredient(BRONZE_CANNONBALL, 2), new Ingredient(RUBIUM_SPLINTERS, 10)),
			new Product(INCENDIARY_CANNONBALL, IRON_INCENDIARY_CANNONBALL, new Ingredient(IRON_CANNONBALL, 2), new Ingredient(RUBIUM_SPLINTERS, 10)),
			new Product(INCENDIARY_CANNONBALL, STEEL_INCENDIARY_CANNONBALL, new Ingredient(STEEL_CANNONBALL, 2), new Ingredient(RUBIUM_SPLINTERS, 10)),
			new Product(INCENDIARY_CANNONBALL, MITHRIL_INCENDIARY_CANNONBALL, new Ingredient(MITHRIL_CANNONBALL, 2), new Ingredient(RUBIUM_SPLINTERS, 10)),
			new Product(INCENDIARY_CANNONBALL, ADAMANT_INCENDIARY_CANNONBALL, new Ingredient(ADAMANT_CANNONBALL, 2), new Ingredient(RUBIUM_SPLINTERS, 10)),
			new Product(INCENDIARY_CANNONBALL, RUNE_INCENDIARY_CANNONBALL, new Ingredient(RUNE_CANNONBALL, 2), new Ingredient(RUBIUM_SPLINTERS, 10)),

            // @formatter:on
	};

	private final int[] widgetProductIds = new int[WIDGET_MAKE_SLOT_COUNT];

	@Inject private Client client;

	@Inject private InventoryManager inventoryManager;

	@Inject private ActionUtils actionUtils;

	@Inject private JewellersChiselModifier jewellersChiselModifier;

	private int selectedIndex = -1;

	private String question;

	@Subscribe
	public void onVarbitChanged(VarbitChanged evt)
	{
		if (evt.getValue() == VAR_SELECTED_INDEX) {
			this.selectedIndex = this.client.getVarpValue(evt.getValue());
		}
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired evt)
	{
		if (evt.getScriptId() == MAKE_X_BUTTON_KEY ||
			evt.getScriptId() == MAKE_X_BUTTON_CLICK) {
			ScriptEvent se = evt.getScriptEvent();
			Widget source = se == null ? null : se.getSource();
			if (source != null) {
				this.selectedIndex = (source.getId() - WIDGET_ID_CHATBOX_FIRST_MAKE_BUTTON);
			}
		}
	}

	@Subscribe
	public void onScriptPostFired(ScriptPostFired evt)
	{
		if (evt.getScriptId() == MAKE_X_SETUP) {
			log.debug("[proc_itembutton_draw] updating products");
			this.updateProducts();
		} else if (evt.getScriptId() == MAKE_X_BUTTON_TRIGGERED) {
			this.onQuestionAnswered();
		}
	}

	protected void unhandled(int itemId)
	{
		log.warn("[*] Unhandled chatbox action");
		log.warn(" |-> Question: {}", this.question);
		log.warn(" |-> Item ID: {}", itemId);
	}

	@Override
	public void setup()
	{
		/*
		 * Cooking
		 */
		this.registerAction(COOKING_TOP_PIZZA, INCOMPLETE_PIZZA, UNCOOKED_PIZZA, PINEAPPLE_PIZZA, ANCHOVY_PIZZA,
				MEAT_PIZZA
		);
		this.registerAction(COOKING_COMBINE_POTATO, POTATO_WITH_BUTTER, POTATO_WITH_CHEESE, EGG_POTATO, CHILLI_POTATO,
				TUNA_POTATO, MUSHROOM_POTATO, SWEETCORN_7088, CHOPPED_TUNA, CHOPPED_GARLIC, CHOPPED_TOMATO,
				CHOPPED_UGTHANKI, SLICED_MUSHROOMS, MINCED_MEAT,UNCOOKED_EGG, TUNA_AND_CORN, EGG_AND_TOMATO,
				CHILLI_CON_CARNE, SPICY_SAUCE,MUSHROOM__ONION
		);
		this.registerAction(COOKING_MIX_GRAPES, UNFERMENTED_WINE, UNFERMENTED_WINE_1996, ZAMORAKS_UNFERMENTED_WINE);
		this.registerAction(COOKING_MIX_DOUGH, BREAD_DOUGH, PASTRY_DOUGH, PITTA_DOUGH, PIZZA_BASE);
		this.registerAction(COOKING_MIXING_PIE, PIE_SHELL,
				PART_MUD_PIE, PART_MUD_PIE_7166, RAW_MUD_PIE,
				PART_GARDEN_PIE, PART_GARDEN_PIE_7174, RAW_GARDEN_PIE,
				PART_FISH_PIE, PART_FISH_PIE_7184, RAW_FISH_PIE,
				PART_ADMIRAL_PIE, PART_ADMIRAL_PIE_7194, RAW_ADMIRAL_PIE,
				PART_WILD_PIE, PART_WILD_PIE_7204, RAW_WILD_PIE,
				PART_SUMMER_PIE, PART_SUMMER_PIE_7214, RAW_SUMMER_PIE,
				UNCOOKED_APPLE_PIE, UNCOOKED_MEAT_PIE, UNCOOKED_BERRY_PIE,
				UNCOOKED_BOTANICAL_PIE, UNCOOKED_MUSHROOM_PIE, UNCOOKED_DRAGONFRUIT_PIE);
		/*
		 * Fletching
		 */
		this.registerAction(FLETCH_ATTACH, Fletching.UNENCHANTED_BOLTS_AND_ARROWS);
		this.registerAction(FLETCH_ATTACH_3T, KEBBIT_BOLTS, MOONLIGHT_ANTLER_BOLTS, SUNLIGHT_ANTLER_BOLTS, LONG_KEBBIT_BOLTS);
		this.registerAction(FLETCH_ATTACH, HEADLESS_ARROW, SEEKING_HEADLESS_ARROW, FLIGHTED_OGRE_ARROW, AMETHYST_BROAD_BOLTS, AMETHYST_ARROW, SEEKING_AMETHYST_ARROW);
		this.registerAction(FLETCH_JAVELIN, Fletching.JAVELINS);
		this.registerAction(FLETCH_CUT_ARROW_SHAFT, ARROW_SHAFT, SEEKING_ARROW_SHAFT, BRUMA_KINDLING, OGRE_ARROW_SHAFT);
		this.registerAction(FLETCH_CUT_JAVELIN_SHAFT, JAVELIN_SHAFT);
		this.registerAction(FLETCH_CUT_TIPS, Fletching.BOLT_TIPS);
		/*
		 *  Crafting
		 */
		this.registerAction(CRAFT_AMETHYST_HEADS_AND_TIPS, Crafting.AMETHYST_HEADS_AND_TIPS);
		/*
		 * Herblore
		 */
		this.registerAction(HERB_MIX_TAR, GUAM_TAR, MARRENTILL_TAR, TARROMIN_TAR, HARRALANDER_TAR);
		this.registerAction(HERB_MIX_POTIONS_3T, GUTHIX_REST3);
		for (Recipe recipe : Herblore.UNFINISHED_POTIONS) {
			this.registerAction(HERB_MIX_UNFINISHED, recipe.getProductId());
		}
		for (Recipe recipe : Herblore.POTIONS) {
			this.registerAction(HERB_MIX_POTIONS, recipe.getIsSelectingIngredientAsProduct() ? recipe.getRequirements()[0].getItemId() : recipe.getProductId()); //TODO Find way to display product when getIsSelectingIngredientAsProduct = true
		}
		for (Recipe recipe : Herblore.POTIONS_3T) {
			this.registerAction(HERB_MIX_POTIONS_3T, recipe.getIsSelectingIngredientAsProduct() ? recipe.getRequirements()[0].getItemId() : recipe.getProductId()); //TODO Find way to display product when getIsSelectingIngredientAsProduct = true
		}
		for (int leaveItem : Woodcutting.LEAVES){
			for (int foodItem : Woodcutting.RATION_FOOD) {
				this.registerAction(MAKING_FORESTERS_RATION, ItemID.FORESTRY_RATION, leaveItem, foodItem);
			}
		}
		/*
		 * Magic
		 */
		//this.registerAction(MAGIC_ENCHANT_BOLTS, Fletching.ENCHANTED_BOLTS);
		/*
		 * Camdozzal fish
		 */
		this.registerAction(COOKING_PREPARING_CAMDOZAAL, RAW_GUPPY, RAW_TETRA, RAW_CAVEFISH, RAW_CATFISH);
		this.registerAction(PRAYER_OFFERING_CAMDOZAAL, GUPPY, TETRA, CAVEFISH, CATFISH);

	}

	private void onQuestionAnswered()
	{
		int currentProductId = this.widgetProductIds[this.selectedIndex];
		int amount = this.getActionCount(currentProductId);
		String question = this.question == null ? "?" : this.question;
		switch (question) {
			case "How many would you like to cook?":
			case "What would you like to cook?":
				this.actionManager.setAction(COOKING, amount, currentProductId);
				break;
			case "How would you like to cut the pineapple?":
				if (currentProductId == PINEAPPLE_RING) {
					amount = Math.min(amount, this.actionUtils.getActionsUntilFull(4, 1));
				}
				this.actionManager.setAction(COOKING_CUT_FRUIT, amount, currentProductId);
				break;
			case "How many would you like to charge?":
				Magic.ChargeOrbSpell spell = Magic.ChargeOrbSpell.byProduct(currentProductId);
				Objects.requireNonNull(spell, "No charge orb spell found for product: " + currentProductId);
				this.actionManager.setAction(
						Action.MAGIC_CHARGE_ORB,
						Math.min(amount, spell.getSpell().getAvailableCasts(this.client)),
						currentProductId
				);
				break;
			case "How many sets of bolts to enchant?":
				int enchantCrossbolBoltAmount = Magic.EnchantCrossbowBoltSpell.getAvailableCasts(client, currentProductId);
				this.actionManager.setAction(
						Action.MAGIC_ENCHANT_BOLTS,
						Math.min(amount, enchantCrossbolBoltAmount),
						currentProductId
				);
				break;
			case "What would you like to smelt?": // Smelting bars
				Product smithingProduct = Recipe.forProduct(MULTI_MATERIAL_PRODUCTS, currentProductId, this.inventoryManager);
				if (smithingProduct != null) {
					if (amount > 0) {
						this.actionManager.setAction(
								smithingProduct.getAction(),
								amount,
								smithingProduct.getIsSelectingIngredientAsProduct() ? smithingProduct.getProductId() : currentProductId
						);
					}
				}
				break;
			case "How many would you like to burn?": // Firemaking tending
			case "What would you like to burn?": // Firemaking tending
				this.actionManager.setAction(FIREMAKING_CAMPFIRE, amount, currentProductId);			
				break;
			case "How many would you like to string?": // Fletching/Stringing
			case "What would you like to string?": // Fletching/Stringing
			case "What would you like to make?": // Various
			case "How many batches would you like?":
			case "How many bars would you like to smith?": // Cannonballs
			case "How many gems would you like to cut?": // Cutting gems
			case "How many do you wish to make?": // Various
			case "How many sets of 15 do you wish to complete?": // Arrows
			case "How many sets of 15 do you wish to feather?": // Headless arrows
			case "How many sets would you like to make?":
			case "How many sets would you like to smith?": // Cannonballs as of 2026/02/19
				// Grimstone furnace must be handled using GRIMSTONE_CANNONBALL_PRODUCTS as it is faster
				WorldPoint grimstoneFurnaceLocation = new WorldPoint(VAR_GRIMSTONE_X_COORD, VAR_GRIMSTONE_Y_COORD, VAR_GRIMSTONE_Z_COORD);

				// Player location to see how close we are to the Grimstone furnace
				if(this.client.getLocalPlayer().getWorldLocation().distanceTo(grimstoneFurnaceLocation) < 20){
					Product recipe = Recipe.forProduct((GRIMSTONE_CANNONBALL_PRODUCTS), currentProductId, this.inventoryManager);
					ProcessRecipe(currentProductId, amount, recipe);
				}
				// if we're not close to the furnace, default to our recipes for regular furnaces
				else{
					Product recipe = Recipe.forProduct(MULTI_MATERIAL_PRODUCTS, currentProductId, this.inventoryManager);
					ProcessRecipe(currentProductId, amount, recipe);
				}
				break;
			case "How many sets of 6 will you make?":
			case "How many sets of 12 will you make?":
			case "How many sets of 24 will you make?":
				if (this.itemActions.get(currentProductId) == FLETCH_CUT_TIPS) {
					int ingredientId;
					switch (currentProductId) {
						case ItemID.OPAL_BOLTTIPS:
							ingredientId = ItemID.OPAL;
							break;
						case ItemID.PEARL_BOLTTIPS:
							ingredientId = question.contains("24") ? ItemID.BIGOYSTERPEARLS : ItemID.SMALLOYSTERPEARLS;
							break;
						case ItemID.XBOWS_BOLT_TIPS_JADE:
							ingredientId = ItemID.JADE;
							break;
						case ItemID.XBOWS_BOLT_TIPS_REDTOPAZ:
							ingredientId = ItemID.RED_TOPAZ;
							break;
						case ItemID.XBOWS_BOLT_TIPS_SAPPHIRE:
							ingredientId = ItemID.SAPPHIRE;
							break;
						case ItemID.XBOWS_BOLT_TIPS_EMERALD:
							ingredientId = ItemID.EMERALD;
							break;
						case ItemID.XBOWS_BOLT_TIPS_RUBY:
							ingredientId = ItemID.RUBY;
							break;
						case ItemID.XBOWS_BOLT_TIPS_DIAMOND:
							ingredientId = ItemID.DIAMOND;
							break;
						case ItemID.XBOWS_BOLT_TIPS_DRAGONSTONE:
							ingredientId = ItemID.DRAGONSTONE;
							break;
						case ItemID.XBOWS_BOLT_TIPS_ONYX:
							ingredientId = ItemID.ONYX;
							break;
						default:
							log.debug("Cannot identify the selected bolt tip ingredient for product {}", currentProductId);
							return;
					}
					Product recipe = new Product(FLETCH_CUT_TIPS, currentProductId, new Ingredient(ingredientId));
					ProcessRecipe(currentProductId, amount, recipe);
					break;
				}
			case "?":
			default:
				WorldPoint seersSpiningWheelLocation = new WorldPoint(VAR_SEER_SPIN_X_COORD, VAR_SEER_SPIN_Y_COORD, VAR_SEER_SPIN_Z_COORD);

				if(this.client.getLocalPlayer().getWorldLocation().distanceTo(seersSpiningWheelLocation) < 5 && client.getVarbitValue(VarbitID.KANDARIN_MEDIUM_REWARD) == 1){
					//still not checking the achievement
					Product recipe = Recipe.forProduct(SEERS_SPIN_DIARY_PRODUCTS, currentProductId, this.inventoryManager);
					if (recipe == null) {
						recipe = Recipe.forProduct(MULTI_MATERIAL_PRODUCTS, currentProductId, this.inventoryManager);
					}
					ProcessRecipe(currentProductId, amount, recipe);

				}else {
					Product recipe = Recipe.forProduct(MULTI_MATERIAL_PRODUCTS, currentProductId, this.inventoryManager);
					ProcessRecipe(currentProductId, amount, recipe);
				}
				break;
		}
	}

	private void ProcessRecipe(int currentProductId, int amount, Product recipe)
	{
		if (recipe != null) {
			int available = recipe.getMakeProductCount(this.inventoryManager);
			amount = Math.min(amount, available);
			if (amount > 0) {
				int productId = recipe.getIsSelectingIngredientAsProduct() ? recipe.getProductId() : currentProductId;
				if (recipe.getAction() == CRAFT_CUT_GEMS || recipe.getAction() == FLETCH_CUT_TIPS) {
					this.jewellersChiselModifier.provideRecipe(recipe);
				}
				this.actionManager.setAction(recipe.getAction(), amount, productId);
			}
		}
		else {
			this.setActionByItemId(currentProductId, amount);
		}
	}

	private void updateProducts()
	{
		for (int slotIndex = 0; slotIndex < WIDGET_MAKE_SLOT_COUNT; slotIndex++) {
			Widget slotWidget = this.client.getWidget(WIDGET_MAKE_PARENT, WIDGET_MAKE_SLOT_START + slotIndex);
			Widget container = slotWidget == null ? null : slotWidget.getChild(WIDGET_MAKE_SLOT_ITEM);
			int id = container == null ? -1 : container.getItemId();
			if (id != -1 && id != HOURGLASS && id != HOURGLASS_12841) {
				this.widgetProductIds[slotIndex] = id;
			}
		}
		Widget questionWidget = this.client.getWidget(WIDGET_MAKE_PARENT, WIDGET_MAKE_QUESTION);
		this.question = questionWidget == null ? null : questionWidget.getText();
		log.debug("updated products: {}", Arrays.toString(this.widgetProductIds));
	}

	private int getActionCount(int productId)
	{
		int n = this.client.getVarcIntValue(VAR_MAKE_AMOUNT);
		for (Smithing.Bar bar : Smithing.Bar.values()) {
			if (productId == bar.getItemId()) {
				return Math.min(n, bar.countAvailableOres(this.client));
			}
		}
		for (Cooking.Cookable entry : Cooking.Cookable.values()) {
			IDs raw = entry.getRaw(), cooked = entry.getCooked();
			if (cooked.contains(productId)) {
				int rawFish = this.inventoryManager.getItemCount(raw::contains);
				return Math.min(n, rawFish);
			}
		}
		for (Cooking.CamdozaalFish fish : Cooking.CamdozaalFish.values()) {
			IDs raw = new IDs(fish.getItemId());
			if (productId == fish.getItemId()) {
				int rawFish = this.inventoryManager.getItemCount(raw::contains);
				return Math.min(n, rawFish);
			}
		}
		Product specialCannonballRecipe = Recipe.forProduct(MULTI_MATERIAL_PRODUCTS, productId, this.inventoryManager);
		if (specialCannonballRecipe != null
			&& (specialCannonballRecipe.getAction() == INCENDIARY_CANNONBALL
			|| specialCannonballRecipe.getAction() == CHAINSHOT_CANNONBALL))
		{
			return Math.min(Math.min(28, n), specialCannonballRecipe.getMakeProductCount(this.inventoryManager));
		}

		return n;
	}

}