package com.github.calebwhiting.runelite.plugins.actionprogress;

import com.github.calebwhiting.runelite.api.InventoryManager;
import com.github.calebwhiting.runelite.data.Recipe;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.eventbus.Subscribe;

/**
 * Models the Jeweller's chisel effects relevant to action progress.
 * Cutting bolt tips takes 2 ticks instead of 5.
 * 10% chance to craft 2 gems and 10% chance to fletch 2 bolt tips in a single action.
 * Gems have a chat message on chisel activation but bolt tips do not.
 * Jeweller's chisel applies when it's in the inventory, even when using a regular chisel on gems.
 *
 * Make-X determines the number of actions constrained by available inputs.
 * 27 gems with 3 chisel activations will perform 24 actions.
 * 10 gems with 5 actions will process between 5 and 10 actions.
 */
@Singleton
public class JewellersChiselModifier implements ActionModifier
{
	private final Client client;
	private final InventoryManager inventoryManager;
	private final ActionManager actionManager;

	private Recipe recipe;

	@Inject
	JewellersChiselModifier(Client client, InventoryManager inventoryManager, ActionManager actionManager)
	{
		this.client = client;
		this.inventoryManager = inventoryManager;
		this.actionManager = actionManager;
	}

	public void provideRecipe(Recipe recipe)
	{
		this.recipe = recipe;
	}

	@Override
	public void onActionStarted(Action action, int productId)
	{
		if (recipe == null) {
			return;
	}
		boolean jewellersChiselAction = (action == Action.CRAFT_CUT_GEMS || action == Action.FLETCH_CUT_TIPS) && isJewellersChiselPresent();
		if (!jewellersChiselAction || recipe.getProductId() != productId) {
			recipe = null;
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged evt)
	{
		if (recipe == null || evt.getContainerId() != InventoryID.INV) {
			return;
		}
		int actionCount = actionManager.getActionCount();
		int completedActions;
		if (actionManager.getCurrentAction() == Action.FLETCH_CUT_TIPS) {
			int elapsedTicks = client.getTickCount() - actionManager.getActionStartTick();
			completedActions = Math.max(1, (elapsedTicks + 1) / 2);
		} else {
			completedActions = actionManager.getCurrentActionProcessed() + 1;
		}
		int remaining = recipe.getMakeProductCount(inventoryManager);
		int adjusted = Math.min(actionCount, completedActions + remaining);
		actionManager.adjustActionCount(adjusted);
	}

	@Override
	public int[] adjustTickTimes(Action action, int[] tickTimes)
	{
		return action == Action.FLETCH_CUT_TIPS && isJewellersChiselPresent() ? new int[]{2} : tickTimes;
	}

	private boolean isJewellersChiselPresent()
	{
		ItemContainer inventory = client.getItemContainer(InventoryID.INV);
		return inventory != null && inventory.contains(ItemID.JEWELLERS_CHISEL);
	}

	@Override
	public void reset()
	{
		recipe = null;
	}
}
