package com.github.calebwhiting.runelite.plugins.actionprogress;

/**
 * An action modifier may adjust an estimate and track events during an action.
 * Hooks run on the client thread; event subscriptions are registered by the plugin.
 */
public interface ActionModifier
{
	/**
	 * Called for every accepted action. Actions may be interrupted with more actions starting without `reset`.
	 * Discard state belonging to the previous action as needed.
	 */
	default void onActionStarted(Action action, int productId)
	{
	}

	/**
	 * Adjusts timings for the given action; may be called before onActionStarted.
	 */
	default int[] adjustTickTimes(Action action, int[] tickTimes)
	{
		return tickTimes;
	}

	/**
	 * Clears action state when an action finishes, is interrupted, or the plugin shuts down.
	 */
	default void reset()
	{
	}
}
