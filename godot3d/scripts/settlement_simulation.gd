extends Node
## Lightweight settlement economy for the first Godot gameplay slice.
## All values are local game state and can later be migrated to a save schema.

signal state_changed

const SAVE_PATH := "user://shahanshah_settlement.json"

var resources: Dictionary = {
	"wood": 120,
	"food": 80,
	"stone": 60,
	"gold": 35
}
var farms: int = 1
var sheep: int = 2
var cows: int = 1
var ships: int = 0
var passengers: int = 0
var ship_capacity: int = 8
var production_clock: float = 0.0

func _process(delta: float) -> void:
	production_clock += delta
	if production_clock >= 10.0:
		production_clock -= 10.0
		_produce_food()

func _produce_food() -> void:
	var produced := farms * 2 + sheep + cows * 2
	resources["food"] = int(resources.get("food", 0)) + produced
	state_changed.emit()

func gather_wood(amount: int = 10) -> void:
	resources["wood"] = int(resources.get("wood", 0)) + max(1, amount)
	state_changed.emit()

func build_farm() -> bool:
	if not _can_pay({"wood": 20, "stone": 10}):
		return false
	_pay({"wood": 20, "stone": 10})
	farms += 1
	state_changed.emit()
	return true

func buy_sheep() -> bool:
	if not _can_pay({"gold": 8, "food": 5}):
		return false
	_pay({"gold": 8, "food": 5})
	sheep += 1
	state_changed.emit()
	return true

func build_ship() -> bool:
	if not _can_pay({"wood": 45, "stone": 15}):
		return false
	_pay({"wood": 45, "stone": 15})
	ships += 1
	state_changed.emit()
	return true

func trade_wood_for_gold() -> bool:
	if not _can_pay({"wood": 20}):
		return false
	_pay({"wood": 20})
	resources["gold"] = int(resources.get("gold", 0)) + 5
	state_changed.emit()
	return true

func trade_food_for_gold() -> bool:
	if not _can_pay({"food": 20}):
		return false
	_pay({"food": 20})
	resources["gold"] = int(resources.get("gold", 0)) + 5
	state_changed.emit()
	return true

func board_passenger() -> bool:
	if ships <= 0 or passengers >= ships * ship_capacity:
		return false
	passengers += 1
	state_changed.emit()
	return true

func disembark_passenger() -> bool:
	if passengers <= 0:
		return false
	passengers -= 1
	state_changed.emit()
	return true

func _can_pay(cost: Dictionary) -> bool:
	for key in cost:
		if int(resources.get(key, 0)) < int(cost[key]):
			return false
	return true

func _pay(cost: Dictionary) -> void:
	for key in cost:
		resources[key] = int(resources.get(key, 0)) - int(cost[key])

func save_game() -> bool:
	var payload := {
		"version": 2,
		"resources": resources,
		"farms": farms,
		"sheep": sheep,
		"cows": cows,
		"ships": ships,
		"passengers": passengers
	}
	var file := FileAccess.open(SAVE_PATH, FileAccess.WRITE)
	if file == null:
		return false
	file.store_string(JSON.stringify(payload))
	return true

func load_game() -> bool:
	if not FileAccess.file_exists(SAVE_PATH):
		return false
	var file := FileAccess.open(SAVE_PATH, FileAccess.READ)
	if file == null:
		return false
	var parsed: Variant = JSON.parse_string(file.get_as_text())
	if typeof(parsed) != TYPE_DICTIONARY:
		return false
	resources = parsed.get("resources", resources)
	farms = int(parsed.get("farms", farms))
	sheep = int(parsed.get("sheep", sheep))
	cows = int(parsed.get("cows", cows))
	ships = int(parsed.get("ships", ships))
	passengers = clampi(int(parsed.get("passengers", passengers)), 0, ships * ship_capacity)
	state_changed.emit()
	return true
