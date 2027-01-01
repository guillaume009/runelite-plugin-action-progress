package com.github.calebwhiting.runelite.plugins.actionprogress;

import com.github.calebwhiting.runelite.api.InventoryManager;
import com.github.calebwhiting.runelite.api.InterruptManager;
import com.github.calebwhiting.runelite.api.TickManager;
import com.github.calebwhiting.runelite.api.event.Interrupt;
import com.github.calebwhiting.runelite.data.Ingredient;
import com.github.calebwhiting.runelite.data.Recipe;
import com.github.calebwhiting.runelite.plugins.actionprogress.event.ActionStartedEvent;
import com.google.inject.Guice;
import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.CreationException;
import com.google.inject.Key;
import com.google.inject.TypeLiteral;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.eventbus.EventBus;
import org.junit.Test;
import org.mockito.InOrder;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class JewellersChiselModifierTest
{
	private static final Recipe DIAMOND_TIPS = new Recipe(ItemID.XBOWS_BOLT_TIPS_DIAMOND, new Ingredient(ItemID.DIAMOND));
	private static final Recipe RUBY_TIPS = new Recipe(ItemID.XBOWS_BOLT_TIPS_RUBY, new Ingredient(ItemID.RUBY));
	private static final Recipe ONYX_TIPS = new Recipe(ItemID.XBOWS_BOLT_TIPS_ONYX, new Ingredient(ItemID.ONYX));
	private static final Recipe SMALL_PEARL_TIPS = new Recipe(ItemID.PEARL_BOLTTIPS, new Ingredient(ItemID.SMALLOYSTERPEARLS));
	private static final Recipe LARGE_PEARL_TIPS = new Recipe(ItemID.PEARL_BOLTTIPS, new Ingredient(ItemID.BIGOYSTERPEARLS));
	private static class PluginInjectionRoot
	{
		@Inject private ActionManager actionManager;
	}

	private static class GemActionManager extends ActionManager
	{
		private final Client client = mock(Client.class);
		private final ItemContainer inventory = mock(ItemContainer.class);
		private JewellersChiselModifier chisel;
		private int count;
		private int processed;
		private Action currentAction = Action.CRAFT_CUT_GEMS;

		private void startAction(Action action, int actionCount, int productId)
		{
			count = actionCount;
			currentAction = action;
			chisel.onActionStarted(action, productId);
		}

		@Override
		public Action getCurrentAction()
		{
			return currentAction;
		}

		@Override
		public int getActionCount()
		{
			return count;
		}

		@Override
		public int getCurrentActionProcessed()
		{
			return processed;
		}

		@Override
		void adjustActionCount(int adjusted)
		{
			count = adjusted;
		}

		private void startGemAction(int actionCount, int availableInputs)
		{
			when(inventory.getItems()).thenReturn(new Item[]{new Item(ItemID.UNCUT_DIAMOND, availableInputs)});
			chisel.provideRecipe(new Recipe(ItemID.DIAMOND, new Ingredient(ItemID.UNCUT_DIAMOND)));
			startAction(Action.CRAFT_CUT_GEMS, actionCount, ItemID.DIAMOND);
		}

		private int changeInventory(int remainingInputs, int processedActions)
		{
			processed = processedActions;
			when(inventory.getItems()).thenReturn(new Item[]{new Item(ItemID.UNCUT_DIAMOND, remainingInputs)});
			chisel.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, inventory));
			return count;
		}
	}

	private static class FixtureInventoryManager extends InventoryManager
	{
		private final Client client;

		private FixtureInventoryManager(Client client)
		{
			this.client = client;
		}

		@Override
		public Stream<Item> getItems()
		{
			return Arrays.stream(client.getItemContainer(InventoryID.INV).getItems());
		}

		@Override
		public int getItemCountById(int... ids)
		{
			return getItems().filter(item -> Arrays.stream(ids).anyMatch(id -> id == item.getId()))
					.mapToInt(Item::getQuantity).sum();
		}
	}

	private static JewellersChiselModifier chiselFor(GemActionManager manager)
	{
		when(manager.client.getItemContainer(InventoryID.INV)).thenReturn(manager.inventory);
		when(manager.inventory.contains(ItemID.JEWELLERS_CHISEL)).thenReturn(true);
		JewellersChiselModifier chisel = new JewellersChiselModifier(manager.client, new FixtureInventoryManager(manager.client), manager);
		manager.chisel = chisel;
		return chisel;
	}

	private static class BoltTipFixture
	{
		private final Client client = mock(Client.class);
		private final ActionManager actionManager = mock(ActionManager.class);
		private final ItemContainer inventory = mock(ItemContainer.class);
		private final JewellersChiselModifier chisel = new JewellersChiselModifier(client, new FixtureInventoryManager(client), actionManager);
		private Recipe recipe;
		private int count;

		private BoltTipFixture()
		{
			when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
			when(inventory.contains(ItemID.JEWELLERS_CHISEL)).thenReturn(true);
			when(actionManager.getCurrentAction()).thenReturn(Action.FLETCH_CUT_TIPS);
			when(actionManager.getActionStartTick()).thenReturn(100);
			when(actionManager.getActionCount()).thenAnswer(invocation -> count);
			doAnswer(invocation -> {
				count = invocation.getArgument(0);
				return null;
			}).when(actionManager).adjustActionCount(anyInt());
		}

		private void start(Recipe recipe, int actionCount, int inputCount, int tipCount)
		{
			start(recipe, actionCount, new Item(recipe.getRequirements()[0].getItemId(), inputCount),
					new Item(recipe.getProductId(), tipCount));
		}

		private void start(Recipe recipe, int actionCount, Item... items)
		{
			this.recipe = recipe;
			count = actionCount;
			when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
			when(inventory.getItems()).thenReturn(items);
			chisel.provideRecipe(recipe);
			chisel.onActionStarted(Action.FLETCH_CUT_TIPS, recipe.getProductId());
		}

		private int changeInventory(int inputCount, int tipCount, int tick)
		{
			ItemContainer changedInventory = mock(ItemContainer.class);
			when(changedInventory.getItems()).thenReturn(new Item[]{
					new Item(recipe.getRequirements()[0].getItemId(), inputCount), new Item(recipe.getProductId(), tipCount)});
			when(client.getItemContainer(InventoryID.INV)).thenReturn(changedInventory);
			when(client.getTickCount()).thenReturn(tick);
			chisel.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, changedInventory));
			return count;
		}
	}

	private static class ActionManagerFixture
	{
		private final Client client = mock(Client.class);
		private final ItemContainer inventory = mock(ItemContainer.class);
		private final ActionManager manager;
		private final JewellersChiselModifier chisel;
		private final Recipe recipe = new Recipe(ItemID.DIAMOND, new Ingredient(ItemID.UNCUT_DIAMOND));

		private ActionManagerFixture()
		{
			when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
			when(inventory.contains(ItemID.JEWELLERS_CHISEL)).thenReturn(true);
			when(inventory.getItems()).thenReturn(new Item[]{new Item(ItemID.UNCUT_DIAMOND, 10)});
			Injector injector = Guice.createInjector(binder -> {
				binder.bind(Client.class).toInstance(client);
				binder.bind(InventoryManager.class).toInstance(new FixtureInventoryManager(client));
				binder.bind(ActionProgressConfig.class).toInstance(new ActionProgressConfig() {});
				binder.bind(EventBus.class).toInstance(mock(EventBus.class));
				binder.bind(InterruptManager.class).toInstance(mock(InterruptManager.class));
				binder.bind(TickManager.class).toInstance(mock(TickManager.class));
				new ActionProgressPlugin().configure(binder);
			});
			manager = injector.getInstance(ActionManager.class);
			chisel = injector.getInstance(JewellersChiselModifier.class);
		}

		private void start()
		{
			chisel.provideRecipe(recipe);
			manager.setAction(Action.CRAFT_CUT_GEMS, 10, ItemID.DIAMOND);
		}

		private void changeInventory(int remaining)
		{
			when(inventory.getItems()).thenReturn(new Item[]{new Item(ItemID.UNCUT_DIAMOND, remaining)});
			chisel.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, inventory));
		}
	}

	@Test
	public void matchingGemRecipeTracksInventory()
	{
		GemActionManager manager = new GemActionManager();
		chiselFor(manager);
		manager.startGemAction(5, 7);

		int count = manager.changeInventory(5, 0);
		assertEquals(5, count);
		count = manager.changeInventory(3, 1);
		assertEquals(5, count);
		assertEquals(4, manager.changeInventory(1, 2));
	}

	@Test
	public void mismatchedProductDoesNotStartTracking()
	{
		GemActionManager manager = new GemActionManager();
		JewellersChiselModifier chisel = chiselFor(manager);
		chisel.provideRecipe(new Recipe(ItemID.DIAMOND, new Ingredient(ItemID.UNCUT_DIAMOND)));
		manager.startAction(Action.CRAFT_CUT_GEMS, 10, ItemID.RUBY);

		assertEquals(10, manager.changeInventory(8, 0));
	}

	@Test
	public void chiselActionWithoutRecipeDoesNotCrash()
	{
		GemActionManager manager = new GemActionManager();
		JewellersChiselModifier chisel = chiselFor(manager);

		chisel.onActionStarted(Action.CRAFT_CUT_GEMS, ItemID.DIAMOND);
		assertEquals(0, manager.changeInventory(8, 0));
	}

	@Test
	public void providedRecipeTracksInventoryThroughActionManagerStart()
	{
		ActionManagerFixture fixture = new ActionManagerFixture();
		fixture.start();
		fixture.changeInventory(8);
		assertEquals(9, fixture.manager.getActionCount());
	}

	@Test
	public void modifierStartAndResetFollowActionLifecycle()
	{
		ActionModifier modifier = mock(ActionModifier.class, CALLS_REAL_METHODS);
		EventBus eventBus = mock(EventBus.class);
		Injector injector = Guice.createInjector(binder -> {
			binder.bind(Client.class).toInstance(mock(Client.class));
			binder.bind(ActionProgressConfig.class).toInstance(new ActionProgressConfig() {});
			binder.bind(EventBus.class).toInstance(eventBus);
			binder.bind(InterruptManager.class).toInstance(mock(InterruptManager.class));
			binder.bind(TickManager.class).toInstance(mock(TickManager.class));
			binder.bind(new TypeLiteral<List<ActionModifier>>() {}).toInstance(Collections.singletonList(modifier));
		});
		ActionManager manager = injector.getInstance(ActionManager.class);

		manager.setAction(Action.CRAFT_CUT_GEMS, 10, ItemID.DIAMOND);
		InOrder order = inOrder(modifier, eventBus);
		order.verify(modifier).onActionStarted(Action.CRAFT_CUT_GEMS, ItemID.DIAMOND);
		order.verify(eventBus).post(any(ActionStartedEvent.class));
		manager.setAction(Action.FLETCH_ATTACH_TIPS, 10, ItemID.DIAMOND);
		verify(modifier, never()).reset();
		verify(modifier).onActionStarted(Action.FLETCH_ATTACH_TIPS, ItemID.DIAMOND);

		Interrupt consumed = new Interrupt(this);
		consumed.setConsumed(true);
		manager.onInterrupt(consumed);
		verify(modifier, never()).reset();
		manager.onInterrupt(new Interrupt(this));
		verify(modifier).reset();
	}

	@Test
	public void interruptionAndCompletionClearRecipe()
	{
		ActionManagerFixture fixture = new ActionManagerFixture();
		fixture.start();
		fixture.manager.onInterrupt(new Interrupt(this));
		fixture.changeInventory(8);
		assertEquals(-1, fixture.manager.getActionCount());

		fixture.start();
		when(fixture.client.getTickCount()).thenReturn(fixture.manager.getActionEndTick());
		fixture.manager.onGameTick(new GameTick());
		fixture.changeInventory(6);
		assertEquals(-1, fixture.manager.getActionCount());
	}

	@Test
	public void gemInventoryChangesUseAllRecipeRequirements()
	{
		GemActionManager manager = new GemActionManager();
		JewellersChiselModifier chisel = chiselFor(manager);
		chisel.provideRecipe(new Recipe(ItemID.DIAMOND,
				new Ingredient(ItemID.UNCUT_DIAMOND), new Ingredient(ItemID.RUBY)));
		manager.startAction(Action.CRAFT_CUT_GEMS, 10, ItemID.DIAMOND);
		when(manager.inventory.getItems()).thenReturn(new Item[]{
				new Item(ItemID.UNCUT_DIAMOND, 8), new Item(ItemID.RUBY, 3)});

		chisel.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, manager.inventory));
		assertEquals(4, manager.count);
	}

	@Test
	public void gemInventoryChangesNeverIncreaseActionCount()
	{
		GemActionManager manager = new GemActionManager();
		chiselFor(manager);
		manager.startGemAction(5, 10);

		assertEquals(5, manager.changeInventory(20, 0));
		assertEquals(3, manager.changeInventory(2, 0));
		assertEquals(3, manager.changeInventory(10, 1));
	}

	@Test
	public void gemInventoryChangesIgnoreOtherContainersAndHandleNoIngredients()
	{
		GemActionManager manager = new GemActionManager();
		JewellersChiselModifier chisel = chiselFor(manager);
		manager.startGemAction(10, 10);
		when(manager.inventory.getItems()).thenReturn(new Item[0]);

		chisel.onItemContainerChanged(new ItemContainerChanged(-1, manager.inventory));
		assertEquals(10, manager.count);
		chisel.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, manager.inventory));
		assertEquals(1, manager.count);
	}

	@Test
	public void gemTrackingDoesNotStartWithoutJewellersChisel()
	{
		GemActionManager manager = new GemActionManager();
		chiselFor(manager);
		when(manager.inventory.contains(ItemID.JEWELLERS_CHISEL)).thenReturn(false);
		manager.startGemAction(10, 10);

		assertEquals(10, manager.changeInventory(8, 0));
	}

	@Test
	public void pluginRegistersSharedActionModifiers()
	{
		JewellersChiselModifier chisel = new JewellersChiselModifier(null, null, null);
		FletchingKnifeModifier knife = new FletchingKnifeModifier();
		Injector injector = Guice.createInjector(binder -> {
			binder.bind(Client.class).toProvider(() -> {
				throw new IllegalStateException("test client unavailable");
			});
			binder.bind(ActionProgressConfig.class).toInstance(new ActionProgressConfig() {});
			binder.bind(JewellersChiselModifier.class).toProvider(() -> chisel);
			binder.bind(FletchingKnifeModifier.class).toProvider(() -> knife);
			new ActionProgressPlugin().configure(binder);
		});
		Key<List<ActionModifier>> key = Key.get(new TypeLiteral<List<ActionModifier>>() {});
		List<ActionModifier> modifiers = injector.getInstance(key);
		assertEquals(2, modifiers.size());
		assertSame(chisel, modifiers.get(0));
		assertSame(knife, modifiers.get(1));
		assertSame(modifiers, injector.getInstance(key));
	}

	@Test
	public void modifierResetStopsTrackingAndUnrelatedActionsKeepTheirTimings()
	{
		GemActionManager manager = new GemActionManager();
		JewellersChiselModifier chisel = chiselFor(manager);
		manager.startGemAction(10, 10);

		chisel.reset();
		manager.currentAction = null;
		assertEquals(10, manager.changeInventory(8, 0));
		int[] timings = Action.CRAFT_CUT_GEMS.getTickTimes();
		assertSame(timings, chisel.adjustTickTimes(Action.CRAFT_CUT_GEMS, timings));
	}

	@Test
	public void pluginChildInjectorResolvesActionManagerBeforeRequestingClient()
	{
		Injector parent = Guice.createInjector(binder -> binder.bind(Client.class).toProvider(() -> {
			throw new IllegalStateException("test client unavailable");
		}));
		try {
			parent.createChildInjector(binder -> {
				binder.bind(ActionProgressConfig.class).toInstance(new ActionProgressConfig() {});
				new ActionProgressPlugin().configure(binder);
				binder.bind(PluginInjectionRoot.class).toInstance(new PluginInjectionRoot());
			});
			fail("Expected the test client provider to fail");
		} catch (CreationException ex) {
			assertTrue(ex.getMessage().contains("test client unavailable"));
		}
	}

	@Test
	public void tracksBoltTipIngredientFromRecipe()
	{
		BoltTipFixture fixture = new BoltTipFixture();
		fixture.start(DIAMOND_TIPS, 10, 10, 0);
		assertEquals(9, fixture.changeInventory(8, 24, 101));
	}

	@Test
	public void tracksPearlIngredientsFromTheirRecipes()
	{
		BoltTipFixture fixture = new BoltTipFixture();
		fixture.start(SMALL_PEARL_TIPS, 10,
				new Item(ItemID.SMALLOYSTERPEARLS, 10), new Item(ItemID.BIGOYSTERPEARLS, 7));
		assertEquals(9, fixture.changeInventory(8, 12, 101));

		fixture.chisel.reset();
		fixture.start(LARGE_PEARL_TIPS, 7,
				new Item(ItemID.SMALLOYSTERPEARLS, 10), new Item(ItemID.BIGOYSTERPEARLS, 7));
		assertEquals(6, fixture.changeInventory(5, 48, 101));

		BoltTipFixture fallback = new BoltTipFixture();
		fallback.start(SMALL_PEARL_TIPS, 10, 10, 0);
		assertEquals(9, fallback.changeInventory(8, 24, 101));
	}

	@Test
	public void doubleCutDetectionDoesNotRequireMatchingOutput()
	{
		BoltTipFixture fixture = new BoltTipFixture();
		fixture.start(RUBY_TIPS, 10, 10, 0);
		assertEquals(9, fixture.changeInventory(8, 0, 101));
		assertEquals(8, fixture.changeInventory(6, 24, 103));
	}

	@Test
	public void confirmedDoubleCutsReduceInventoryLimitedActionCount()
	{
		GemActionManager manager = new GemActionManager();
		chiselFor(manager);
		manager.startGemAction(28, 10);
		manager.count = 10;

		int count = manager.changeInventory(8, 0);
		assertEquals(9, count);
		assertEquals(8, manager.changeInventory(6, 1));
	}

	@Test
	public void initialActionCountActsAsLimitWhenInventoryIsTheConstraint()
	{
		GemActionManager manager = new GemActionManager();
		chiselFor(manager);
		manager.startGemAction(10, 10);

		assertEquals(9, manager.changeInventory(8, 0));
	}

	@Test
	public void excessGemsAreConsumedBeforeMakeXEstimateShrinks()
	{
		GemActionManager manager = new GemActionManager();
		chiselFor(manager);
		manager.startGemAction(5, 7);

		int count = manager.changeInventory(5, 0);
		assertEquals(5, count);
		count = manager.changeInventory(3, 1);
		assertEquals(5, count);
		assertEquals(4, manager.changeInventory(1, 2));
	}

	@Test
	public void unrelatedActionStopsGemTracking()
	{
		GemActionManager manager = new GemActionManager();
		chiselFor(manager);
		manager.startGemAction(10, 10);

		manager.startAction(Action.FLETCH_ATTACH_TIPS, 10, ItemID.DIAMOND);
		assertEquals(10, manager.changeInventory(8, 0));
		manager.startGemAction(10, 10);
		assertEquals(9, manager.changeInventory(8, 0));
		assertEquals(8, manager.changeInventory(6, 1));
	}

	@Test
	public void neverReducesCountBelowCurrentAction()
	{
		GemActionManager manager = new GemActionManager();
		chiselFor(manager);
		manager.startGemAction(10, 10);

		assertEquals(10, manager.changeInventory(0, 9));
	}

	@Test
	public void gemActionRestartsWithFreshRecipe()
	{
		GemActionManager manager = new GemActionManager();
		JewellersChiselModifier chisel = chiselFor(manager);
		manager.startGemAction(10, 10);
		assertEquals(9, manager.changeInventory(8, 0));

		chisel.reset();
		manager.currentAction = null;
		assertEquals(9, manager.changeInventory(6, 1));
		manager.startGemAction(10, 10);
		assertEquals(9, manager.changeInventory(8, 0));
	}

	@Test
	public void boltTipDoubleCutAdjustsCountWithoutExperience()
	{
		BoltTipFixture fixture = new BoltTipFixture();
		fixture.start(DIAMOND_TIPS, 28, 10, 100);
		fixture.count = 10;

		assertEquals(10, fixture.changeInventory(9, 112, 101));
		assertEquals(9, fixture.changeInventory(7, 136, 103));
		assertEquals(8, fixture.changeInventory(5, 160, 105));
	}

	@Test
	public void boltTipMakeXUsesSurplusBeforeReducingTheTotal()
	{
		BoltTipFixture fixture = new BoltTipFixture();
		fixture.start(DIAMOND_TIPS, 5, 7, 0);

		assertEquals(5, fixture.changeInventory(5, 24, 101));
		assertEquals(5, fixture.changeInventory(3, 48, 103));
		assertEquals(4, fixture.changeInventory(1, 72, 105));
	}

	@Test
	public void singleInputsDoNotCountAsDoubleCuts()
	{
		BoltTipFixture fixture = new BoltTipFixture();
		fixture.start(DIAMOND_TIPS, 10, 10, 0);

		assertEquals(10, fixture.changeInventory(9, 12, 101));
		assertEquals(10, fixture.changeInventory(8, 24, 103));
		assertEquals(9, fixture.changeInventory(6, 48, 105));
	}

	@Test
	public void pearlAndOnyxDoubleCutsTrackTheirInputs()
	{
		BoltTipFixture fixture = new BoltTipFixture();
		fixture.start(SMALL_PEARL_TIPS, 10, 10, 0);
		assertEquals(9, fixture.changeInventory(8, 12, 101));

		fixture.start(LARGE_PEARL_TIPS, 10, 10, 0);
		assertEquals(9, fixture.changeInventory(8, 48, 101));

		fixture.start(ONYX_TIPS, 10, 10, 0);
		assertEquals(9, fixture.changeInventory(8, 48, 101));
	}

	@Test
	public void boltTipTrackingHonoursResetAndActionBoundaries()
	{
		BoltTipFixture fixture = new BoltTipFixture();
		JewellersChiselModifier chisel = fixture.chisel;
		fixture.start(DIAMOND_TIPS, 10, 10, 0);
		chisel.reset();
		assertEquals(10, fixture.changeInventory(8, 24, 101));
		verify(fixture.actionManager, never()).adjustActionCount(anyInt());

		fixture.start(DIAMOND_TIPS, 10, 10, 0);
		assertEquals(10, fixture.changeInventory(8, 24, 119));
	}

	@Test
	public void boltTipCountDoesNotFallBelowCompletedActions()
	{
		assertBoltTipCountAtTick(101, 1);
		assertBoltTipCountAtTick(102, 1);
		assertBoltTipCountAtTick(103, 2);
		assertBoltTipCountAtTick(104, 2);
	}

	private void assertBoltTipCountAtTick(int tick, int expected)
	{
		BoltTipFixture fixture = new BoltTipFixture();
		fixture.start(DIAMOND_TIPS, 2, 2, 0);
		assertEquals(expected, fixture.changeInventory(0, 24, tick));
	}

	@Test
	public void boltTipTrackingDoesNotStartWithoutJewellersChisel()
	{
		BoltTipFixture fixture = new BoltTipFixture();
		when(fixture.inventory.contains(ItemID.JEWELLERS_CHISEL)).thenReturn(false);
		fixture.start(DIAMOND_TIPS, 10, 10, 0);

		assertEquals(10, fixture.changeInventory(8, 24, 101));
		verify(fixture.actionManager, never()).adjustActionCount(anyInt());
	}

	@Test
	public void boltTipTrackingContinuesIfChiselIsRemoved()
	{
		BoltTipFixture fixture = new BoltTipFixture();
		fixture.start(DIAMOND_TIPS, 10, 10, 0);
		when(fixture.inventory.contains(ItemID.JEWELLERS_CHISEL)).thenReturn(false);
		when(fixture.client.getTickCount()).thenReturn(101);
		when(fixture.actionManager.getCurrentAction()).thenReturn(Action.FLETCH_CUT_TIPS);
		when(fixture.actionManager.getActionStartTick()).thenReturn(100);
		ItemContainer changedInventory = mock(ItemContainer.class);
		when(changedInventory.getItems()).thenReturn(new Item[]{
				new Item(ItemID.DIAMOND, 8), new Item(ItemID.XBOWS_BOLT_TIPS_DIAMOND, 24)});
		when(fixture.client.getItemContainer(InventoryID.INV)).thenReturn(changedInventory);

		fixture.chisel.onItemContainerChanged(new ItemContainerChanged(InventoryID.INV, changedInventory));

		verify(fixture.actionManager).adjustActionCount(9);
	}
}
