package com.github.calebwhiting.runelite.dev;

import com.github.calebwhiting.runelite.api.event.DestinationChanged;
import com.github.calebwhiting.runelite.api.event.LocalRegionChanged;
import com.github.calebwhiting.runelite.data.IDQuery;
import com.google.inject.Inject;
import com.google.inject.Provides;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.Player;
import net.runelite.api.NPC;
import net.runelite.api.Script;
import net.runelite.api.ScriptEvent;
import net.runelite.api.Skill;
import net.runelite.api.ItemContainer;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.*;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import org.apache.commons.text.WordUtils;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@PluginDescriptor(
		name = "Action Diagnostics",
		description = "A tool to find action triggers.",
		developerPlugin = true,
		enabledByDefault = false
)
public class ActionDiagnosticsPlugin extends Plugin
{
	private LinkedList<HistoricEvent> history;

	@Inject private Client client;

	@Inject private ActionDiagnosticsConfig config;

	private IDQuery clientScriptsQuery;

	private int lastTriggerTick = 0;

	// Caches so events aren't spammed with duplicates
	private int[] previousClientVarps;
	private Map<Integer, Object> previousClientVariables;

	private HashMap<Integer, Item[]> inventoryMap;

	private static String getItemName(int id)
	{
		String name = IDQuery.ofItems().getNameString(id);
		return name == null ? String.valueOf(id) : name;
	}

	@Override
	protected void startUp()
	{
		IDQuery.ofScripts();
		this.history = new LinkedList<>();
		this.clientScriptsQuery = new IDQuery(ClientScriptID.class);
		this.previousClientVarps = this.client.getVarps().clone();
		this.previousClientVariables = new HashMap<>(this.client.getVarcMap());
		this.inventoryMap = new HashMap<>();
	}

	@Override
	protected void shutDown() throws Exception
	{
		super.shutDown();
		this.history.clear();
		this.history = null;
		this.clientScriptsQuery = null;
		this.previousClientVarps = null;
		this.previousClientVariables = null;
		this.inventoryMap.clear();
	}

	@Provides
	ActionDiagnosticsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(ActionDiagnosticsConfig.class);
	}

	private void push(String event)
	{
		if (this.history.size() >= this.config.capacity()) {
			this.history.remove();
		}
		HistoricEvent historic = new HistoricEvent(this.client.getTickCount(), event);
		this.history.add(historic);
	}

	private void push(String eventId, Object... args)
	{
		if (args.length % 2 != 0) {
			throw new IllegalArgumentException("Arguments must consist of key/value pairs");
		}
		StringBuilder data = new StringBuilder();
		for (int i = 0; i < args.length; i += 2) {
			if (i > 0) {
				data.append(", ");
			}
			String s;
			Object key = args[i];
			Object value = args[i + 1];
			switch (value == null ? "" : value.getClass().getSimpleName()) {
				case "LocalPoint": {
					LocalPoint localPoint = (LocalPoint) value;
					s = String.format("(%d, %d)", localPoint.getX(), localPoint.getY());
					break;
				}
				case "WorldPoint": {
					WorldPoint worldPoint = (WorldPoint) value;
					s = String.format("(%d, %d, %d)", worldPoint.getX(), worldPoint.getY(), worldPoint.getPlane());
					break;
				}
				default:
					s = String.valueOf(value);
					break;
			}
			data.append(key).append("=\"").append(s).append("\"");
		}
		this.push(String.format("%-20s %s", eventId, data));
	}

	private void trigger()
	{
		int tick = this.client.getTickCount();
		int targetTick = tick - this.config.ticks();
		List<HistoricEvent> events = new LinkedList<>(this.history);
		Map<Object, Integer> eventCounts = new LinkedHashMap<>();
		events.stream().filter(Objects::nonNull).forEach(event ->
		{
			if (event.getTick() == targetTick) {
				int previous = eventCounts.getOrDefault(
						event.getEvent(), 0);
				eventCounts.put(event.getEvent(), previous + 1);
			}
		});
		System.out.println("[" + tick + "] triggered");
		eventCounts.keySet().forEach(event ->
		{
			boolean unique = true;
			for (HistoricEvent e : events) {
				if (e.getTick() != targetTick && e.getTick() > this.lastTriggerTick) {
					if (Objects.equals(event, e.getEvent())) {
						unique = false;
						break;
					}
				}
			}
			if (!unique && this.config.onlyUniqueEvents()) {
				return;
			}
			System.out.println("[" + tick + "] " + (unique ? "[*]" : "   ") + "[" +
							   eventCounts.get(event) + "] " + event);
		});
		this.lastTriggerTick = tick;
	}

	@Subscribe
	public void onDestinationChanged(DestinationChanged evt)
	{
		this.push("destination-change", "from", evt.getFrom(), "to", evt.getTo());
	}

	@Subscribe
	public void onLocalRegionChanged(LocalRegionChanged evt)
	{
		this.push("region-changed", "from", evt.getFrom(), "to", evt.getTo());
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged evt)
	{
		Actor actor = evt.getActor();
		Player local = this.client.getLocalPlayer();
		String animation = IDQuery.ofAnimations().getNameString(actor.getAnimation());
		animation = animation == null ? String.valueOf(actor.getAnimation()) : animation;
		if (local != null && evt.getActor() == local) {
			this.push("animation", "src", "self", "id", animation);
		} else if (local instanceof NPC) {
			NPC npc = (NPC) actor;
			String name = IDQuery.ofNPCs().getNameString(npc.getId());
			name = name == null ? String.valueOf(npc.getId()) : name;
			this.push("animation", "src", "NPC:" + name, "id", animation);
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged evt)
	{
		int varbitId = evt.getVarbitId();
		int varpId = evt.getVarpId();
		int value = evt.getValue();

		// Either varbit or varp, -1 is the flag for varp
		if (varbitId != -1) {
			String name = IDQuery.ofVarbits().getNameString(varbitId);
			this.push("varbit", "index", varbitId, "name", name, "to", evt.getValue());
			return;
		}

		if (value != this.previousClientVarps[varpId]) {
			String name = IDQuery.ofVarps().getNameString(varpId);
			this.push("varp", "index", varpId, "name", name, "from", this.previousClientVarps[varpId], "to", value);
			this.previousClientVarps[varpId] = value;
		}
	}

	@Subscribe
	public void onScriptCallbackEvent(ScriptCallbackEvent evt)
	{
		Script script = evt.getScript();
		String instructions = script.getInstructions() == null ? "[]" :
							  IntStream.of(script.getInstructions())
									   .mapToObj(String::valueOf)
									   .collect(Collectors.joining(", ", "[", "]"));
		String operands = script.getIntOperands() == null ? "[]" :
						  IntStream.of(script.getIntOperands())
								   .mapToObj(String::valueOf)
								   .collect(Collectors.joining(", ", "[", "]"));
		this.push("script-callback", "name", evt.getEventName(), "instructions", instructions, "operands", operands);
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired evt)
	{
		String name = this.clientScriptsQuery.getNameString(evt.getScriptId());
		name = name == null ? String.valueOf(evt.getScriptId()) : name;
		ScriptEvent se = evt.getScriptEvent();
		if (se != null) {
			Object[] args = se.getArguments();
			String argsString = Stream.of(args)
									  .skip(1)
									  .map(String::valueOf)
									  .collect(Collectors.joining(", ", "[", "]"));
			this.push("script-fire", "id", name, "src", se.getSource() == null ? -1 : se.getSource().getId(), "args",
					argsString, "op", se.getOp(), "op-base", se.getOpbase(), "mouse",
					String.format("(%d, %d)", se.getMouseX(), se.getMouseY()), "typed", se.getTypedKeyCode()
			);
		} else {
			this.push("script-begin", "id", name);
		}
	}

	@Subscribe
	public void onScriptPostFired(ScriptPostFired evt)
	{
		String name = this.clientScriptsQuery.getNameString(evt.getScriptId());
		name = name == null ? String.valueOf(evt.getScriptId()) : name;
		this.push("script-end", "id", name);
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed evt)
	{
		this.push("widget-closed", "group", evt.getGroupId(), "mode", evt.getModalMode(), "unload", evt.isUnload());
	}

	@Subscribe
	public void onChatMessage(ChatMessage evt)
	{
		this.push("chat-received", "type", WordUtils.capitalizeFully(evt.getType().name().replace('_', ' ')),
				"message",
				evt.getMessage()
		);
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked evt)
	{
		// Retrieving the id but calling it index? Not sure why but it's not crashing anymore
		int selectedWidgetId = -1;
		if (this.client.getSelectedWidget() != null) {
			selectedWidgetId = this.client.getSelectedWidget().getId();
		}
		this.push("menu-option", "0", evt.getParam0(), "1", evt.getParam1(), "opt", evt.getMenuOption(), "target",
				evt.getMenuTarget(), "action", evt.getMenuAction(), "id", evt.getId(), "selected-index",
				selectedWidgetId
		);
	}

	@Subscribe
	public void onAreaSoundEffectPlayed(AreaSoundEffectPlayed evt)
	{
		this.push("area-sound-effect", "src", evt.getSource() == null ? "null" : evt.getSource().getName(), "id",
				evt.getSoundId(), "pos", String.format("(%d, %d)", evt.getSceneX(), evt.getSceneY()), "range",
				evt.getRange(), "delay", evt.getDelay()
		);
	}

	@Subscribe
	public void onStatChanged(StatChanged evt)
	{
		this.push("stat-changed", "skill", evt.getSkill(), "xp", evt.getXp(), "level", evt.getLevel(), "boost",
				evt.getBoostedLevel()
		);
		if (this.config.trigger() == Trigger.EXPERIENCE) {
			Skill triggerSkill = this.config.experienceTriggerSkill();
			int triggerSize = this.config.experienceTriggerSize();
			if (triggerSkill != Skill.OVERALL && triggerSkill != evt.getSkill()) {
				return;
			}
			if (triggerSize != 0 && evt.getXp() != triggerSize) {
				return;
			}
			this.trigger();
		}
	}

	@Subscribe
	public void onSoundEffectPlayed(SoundEffectPlayed evt)
	{
		this.push("sound-effect", "src", evt.getSource() == null ? "null" : evt.getSource().getName(), "id",
				evt.getSoundId(), "delay", evt.getDelay()
		);
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded evt)
	{
		this.push("widget-loaded", "group", evt.getGroupId());
	}

	@Subscribe
	public void onVarClientIntChanged(VarClientIntChanged evt)
	{
		int index = evt.getIndex();
		int newValue =  this.client.getVarcIntValue(index);
		Object current = previousClientVariables.get(index);
		if (current != null && current.equals(newValue)) {
			return;
		}
		previousClientVariables.put(index, newValue);

		String name = IDQuery.ofVarClientIDs().getNameString(index);
		name = name == null ? String.valueOf(index) : name;
		this.push("int-var", "index", name, "value", newValue);
	}

	@Subscribe
	public void onVarClientStrChanged(VarClientStrChanged evt)
	{
		int index = evt.getIndex();
		String newValue = this.client.getVarcStrValue(index);

		if (newValue.equals(previousClientVariables.get(index))) {
			return;
		}
		previousClientVariables.put(index, newValue);

		String name = IDQuery.ofVarClientIDs().getNameString(index);
		name = name == null ? String.valueOf(index) : name;
		this.push("str-var", "id", name, "value", newValue);
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged evt)
	{
		ItemContainer container = evt.getItemContainer();
		this.push("item-change", "container", container.getId());
		Item[] prev = this.inventoryMap.get(container.getId());
		Item[] curr = new Item[container.size()];
		for (int i = 0; i < container.size(); i++) {
			curr[i] = container.getItem(i);
		}
		if (prev != null) {
			for (int i = 0; i < container.size(); i++) {
				Item a = i < prev.length ? prev[i] : null;
				Item b = i < curr.length ? curr[i] : null;
				if (!Objects.equals(a, b)) {
					this.push(
							"item-change",
							"container",
							evt.getContainerId(),
							"slot",
							i,
							"from-x",
							a == null ? 0 : a.getQuantity(),
							"from",
							a == null ? "null" : getItemName(a.getId()),
							"to-x",
							b == null ? 0 : b.getQuantity(),
							"to",
							b == null ? "null" : getItemName(b.getId())
					);
				}
			}
		}
		this.inventoryMap.put(container.getId(), curr);
	}

}
