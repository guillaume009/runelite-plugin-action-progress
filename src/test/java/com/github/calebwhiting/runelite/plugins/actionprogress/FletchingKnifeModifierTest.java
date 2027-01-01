package com.github.calebwhiting.runelite.plugins.actionprogress;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertSame;

public class FletchingKnifeModifierTest
{
	@Test
	public void knifeSpeedsUpLaterActions()
	{
		int[] timings = {3};
		assertArrayEquals(new int[]{3, 2},
				FletchingKnifeModifier.adjustTickTimes(Action.FLETCH_CUT_BOW, timings, true));
		assertArrayEquals(new int[]{3}, timings);
	}

	@Test
	public void keepsFirstTimingAndReducesLaterTimingsToAtLeastOne()
	{
		assertArrayEquals(new int[]{2, 2, 1},
				FletchingKnifeModifier.adjustTickTimes(Action.FLETCH_CUT_CROSSBOW, new int[]{2, 3, 1}, true));
		assertArrayEquals(new int[]{1, 1},
				FletchingKnifeModifier.adjustTickTimes(Action.FLETCH_CUT_BOW, new int[]{1}, true));
	}

	@Test
	public void leavesUnboostableActionsAndMissingKnifeUnchanged()
	{
		int[] timings = {3};
		assertSame(timings, FletchingKnifeModifier.adjustTickTimes(Action.FLETCH_CUT_BOW, timings, false));
		assertSame(timings, FletchingKnifeModifier.adjustTickTimes(Action.FLETCH_CUT_TIPS, timings, true));
		assertSame(timings, FletchingKnifeModifier.adjustTickTimes(Action.FLETCH_CUT_TIPS_AMETHYST, timings, true));
		assertSame(timings, FletchingKnifeModifier.adjustTickTimes(Action.FLETCH_STRING_BOW, timings, true));
		assertSame(timings, FletchingKnifeModifier.adjustTickTimes(Action.CRAFT_CUT_GEMS, timings, true));
	}
}
