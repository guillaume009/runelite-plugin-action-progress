package com.github.calebwhiting.runelite.plugins.actionprogress.detect;

import com.github.calebwhiting.runelite.api.InventoryManager;
import com.github.calebwhiting.runelite.data.Recipe;
import com.github.calebwhiting.runelite.plugins.actionprogress.Action;
import com.github.calebwhiting.runelite.plugins.actionprogress.ActionManager;
import com.github.calebwhiting.runelite.plugins.actionprogress.ActionUtils;
import com.github.calebwhiting.runelite.plugins.actionprogress.JewellersChiselModifier;
import com.github.calebwhiting.runelite.plugins.actionprogress.Product;
import com.google.inject.Guice;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.stream.Stream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ChatboxDetectorTest
{
	@Test
	public void providesSmallPearlRecipe()
	{
		assertBoltTipRecipe(ItemID.PEARL_BOLTTIPS, "How many sets of 6 will you make?", ItemID.SMALLOYSTERPEARLS);
	}

	@Test
	public void providesLargePearlRecipe()
	{
		assertBoltTipRecipe(ItemID.PEARL_BOLTTIPS, "How many sets of 24 will you make?", ItemID.BIGOYSTERPEARLS);
	}

	@Test
	public void providesOpalRecipe()
	{
		assertBoltTipRecipe(ItemID.OPAL_BOLTTIPS, "How many sets of 12 will you make?", ItemID.OPAL);
	}

	@Test
	public void providesDiamondRecipe()
	{
		assertBoltTipRecipe(ItemID.XBOWS_BOLT_TIPS_DIAMOND, "How many sets of 12 will you make?", ItemID.DIAMOND);
	}

	@Test
	public void providesOnyxRecipe()
	{
		assertBoltTipRecipe(ItemID.XBOWS_BOLT_TIPS_ONYX, "How many sets of 24 will you make?", ItemID.ONYX);
	}

	@Test
	public void providesRecipesForOtherGemBoltTips()
	{
		assertBoltTipRecipe(ItemID.XBOWS_BOLT_TIPS_JADE, "How many sets of 12 will you make?", ItemID.JADE);
		assertBoltTipRecipe(ItemID.XBOWS_BOLT_TIPS_REDTOPAZ, "How many sets of 12 will you make?", ItemID.RED_TOPAZ);
		assertBoltTipRecipe(ItemID.XBOWS_BOLT_TIPS_SAPPHIRE, "How many sets of 12 will you make?", ItemID.SAPPHIRE);
		assertBoltTipRecipe(ItemID.XBOWS_BOLT_TIPS_EMERALD, "How many sets of 12 will you make?", ItemID.EMERALD);
		assertBoltTipRecipe(ItemID.XBOWS_BOLT_TIPS_RUBY, "How many sets of 12 will you make?", ItemID.RUBY);
		assertBoltTipRecipe(ItemID.XBOWS_BOLT_TIPS_DRAGONSTONE, "How many sets of 12 will you make?", ItemID.DRAGONSTONE);
	}

	@Test
	public void boltTipActionCapsRequestedAmountToInventory()
	{
		assertQuestion(ItemID.PEARL_BOLTTIPS, "How many sets of 24 will you make?",
				Action.FLETCH_CUT_TIPS, ItemID.BIGOYSTERPEARLS, 5, 7, 5);
	}

	@Test
	public void unreadablePearlQuestionDoesNotSelectARecipe()
	{
		assertQuestion(ItemID.PEARL_BOLTTIPS, null, Action.FLETCH_CUT_TIPS, null, 10);
	}

	@Test
	public void sharedQuestionDoesNotTreatOtherProductsAsBoltTips()
	{
		assertQuestion(ItemID.ARROW_SHAFT, "How many sets of 12 will you make?", Action.FLETCH_CUT_ARROW_SHAFT, null, 10);
	}

	private void assertBoltTipRecipe(int productId, String question, int inputId)
	{
		assertQuestion(productId, question, Action.FLETCH_CUT_TIPS, inputId, 10);
	}

	private void assertQuestion(int productId, String question, Action expectedAction, Integer inputId, int expectedCount)
	{
		assertQuestion(productId, question, expectedAction, inputId, expectedCount, 10, 10);
	}

	private void assertQuestion(int productId, String question, Action expectedAction, Integer inputId,
			int expectedCount, int smallPearls, int largePearls)
	{
		Client client = mock(Client.class);
		InventoryManager inventoryManager = mock(InventoryManager.class);
		ActionManager actionManager = mock(ActionManager.class);
		JewellersChiselModifier chisel = mock(JewellersChiselModifier.class);
		Player player = mock(Player.class);
		Widget slot = mock(Widget.class);
		Widget product = mock(Widget.class);
		Widget questionWidget = mock(Widget.class);
		when(client.getLocalPlayer()).thenReturn(player);
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3200, 3200, 0));
		when(client.getWidget(270, 14)).thenReturn(slot);
		when(slot.getChild(38)).thenReturn(product);
		when(product.getItemId()).thenReturn(productId);
		when(client.getWidget(270, 5)).thenReturn(questionWidget);
		when(questionWidget.getText()).thenReturn(question);
		when(client.getVarcIntValue(200)).thenReturn(10);
		when(inventoryManager.getItems()).thenAnswer(invocation -> Stream.of(
				new Item(ItemID.SMALLOYSTERPEARLS, smallPearls), new Item(ItemID.BIGOYSTERPEARLS, largePearls),
				new Item(ItemID.OPAL, 10), new Item(ItemID.JADE, 10), new Item(ItemID.RED_TOPAZ, 10),
				new Item(ItemID.SAPPHIRE, 10), new Item(ItemID.EMERALD, 10), new Item(ItemID.RUBY, 10),
				new Item(ItemID.DIAMOND, 10), new Item(ItemID.DRAGONSTONE, 10), new Item(ItemID.ONYX, 10)));
		when(inventoryManager.getItemCountById(ItemID.SMALLOYSTERPEARLS)).thenReturn(smallPearls);
		when(inventoryManager.getItemCountById(ItemID.BIGOYSTERPEARLS)).thenReturn(largePearls);
		when(inventoryManager.getItemCountById(ItemID.OPAL)).thenReturn(10);
		when(inventoryManager.getItemCountById(ItemID.JADE)).thenReturn(10);
		when(inventoryManager.getItemCountById(ItemID.RED_TOPAZ)).thenReturn(10);
		when(inventoryManager.getItemCountById(ItemID.SAPPHIRE)).thenReturn(10);
		when(inventoryManager.getItemCountById(ItemID.EMERALD)).thenReturn(10);
		when(inventoryManager.getItemCountById(ItemID.RUBY)).thenReturn(10);
		when(inventoryManager.getItemCountById(ItemID.DIAMOND)).thenReturn(10);
		when(inventoryManager.getItemCountById(ItemID.DRAGONSTONE)).thenReturn(10);
		when(inventoryManager.getItemCountById(ItemID.ONYX)).thenReturn(10);

		ChatboxDetector detector = Guice.createInjector(binder -> {
			binder.bind(Client.class).toInstance(client);
			binder.bind(InventoryManager.class).toProvider(() -> inventoryManager);
			binder.bind(ActionManager.class).toProvider(() -> actionManager);
			binder.bind(JewellersChiselModifier.class).toProvider(() -> chisel);
			binder.bind(ActionUtils.class).toProvider(() -> mock(ActionUtils.class));
			binder.bind(ItemManager.class).toProvider(() -> mock(ItemManager.class));
		}).getInstance(ChatboxDetector.class);
		detector.setup();
		detector.onScriptPostFired(new ScriptPostFired(2046));
		VarbitChanged selection = new VarbitChanged();
		selection.setValue(2673);
		detector.onVarbitChanged(selection);
		detector.onScriptPostFired(new ScriptPostFired(2052));

		if (inputId == null) {
			verify(chisel, never()).provideRecipe(any());
			verify(actionManager).setAction(expectedAction, expectedCount, productId);
			return;
		}
		ArgumentCaptor<Recipe> recipe = ArgumentCaptor.forClass(Recipe.class);
		InOrder order = inOrder(chisel, actionManager);
		order.verify(chisel).provideRecipe(recipe.capture());
		order.verify(actionManager).setAction(expectedAction, expectedCount, productId);
		assertTrue(recipe.getValue() instanceof Product);
		assertEquals(Action.FLETCH_CUT_TIPS, ((Product) recipe.getValue()).getAction());
		assertEquals(productId, recipe.getValue().getProductId());
		assertEquals(1, recipe.getValue().getRequirements().length);
		assertEquals(inputId.intValue(), recipe.getValue().getRequirements()[0].getItemId());
	}
}
