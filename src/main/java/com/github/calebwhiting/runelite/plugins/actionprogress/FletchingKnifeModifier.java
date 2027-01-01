package com.github.calebwhiting.runelite.plugins.actionprogress;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;

@Singleton
class FletchingKnifeModifier implements ActionModifier
{
	@Inject private Client client;

	@Override
	public int[] adjustTickTimes(Action action, int[] tickTimes)
	{
		ItemContainer wornEquipment = client.getItemContainer(InventoryID.WORN);
		ItemContainer inventory = client.getItemContainer(InventoryID.INV);
		boolean wearingKnife = wornEquipment != null && wornEquipment.contains(ItemID.FLETCHING_KNIFE);
		boolean knifeInInventory = inventory != null && inventory.contains(ItemID.FLETCHING_KNIFE);
		return adjustTickTimes(action, tickTimes, wearingKnife || knifeInInventory);
	}

	static int[] adjustTickTimes(Action action, int[] tickTimes, boolean hasFletchingKnife)
	{
		String name = action.name();
		boolean isBoostableFletchingAction = name.contains("FLETCH") && !name.contains("TIPS") && action.getDescription().equals("Cutting");
		if (!hasFletchingKnife || !isBoostableFletchingAction) {
			return tickTimes;
		}

		int length = tickTimes.length == 1 ? 2 : tickTimes.length;
		int[] adjusted = new int[length];
		adjusted[0] = tickTimes[0];
		for (int i = 1; i < length; i++) {
			int baseTick = i < tickTimes.length ? tickTimes[i] : tickTimes[0];
			adjusted[i] = Math.max(1, baseTick - 1);
		}
		return adjusted;
	}
}
