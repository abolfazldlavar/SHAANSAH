extends Node
## Deterministic settlement economy and roster model. Visual actors are managed by main.gd.
signal state_changed

const SAVE_PATH := "user://shahanshah_settlement.json"
const SAVE_VERSION := 6
const BUILDING_COSTS := {
	"قلعه و دژ":{"wood":80,"stone":120},
	"خانه":{"wood":20,"stone":5},
	"کلبه چوب‌بُر":{"wood":15},
	"مزرعه":{"wood":20,"stone":10},
	"آسیاب":{"wood":30,"stone":10},
	"نانوایی":{"wood":20},
	"بازار":{"wood":30,"stone":10},
	"انبار":{"wood":25},
	"انبار غذا":{"wood":20},
	"چاه":{"wood":10,"stone":15},
	"معدن سنگ":{"wood":25,"stone":15},
	"معدن آهن":{"wood":35,"stone":30},
	"آغل دام":{"wood":30,"stone":10},
	"کلیسا":{"wood":30,"stone":30},
	"مسافرخانه":{"wood":25},
	"پادگان":{"wood":35,"stone":20},
	"میدان تیراندازی":{"wood":25},
	"کارگاه آهنگری":{"wood":20,"stone":20},
	"کارگاه کمان‌سازی":{"wood":20},
	"کارگاه نیزه‌سازی":{"wood":20},
	"کارگاه زره‌سازی":{"wood":25,"stone":10},
	"برج نگهبانی":{"stone":35,"wood":10},
	"دیوار و دروازه":{"stone":20},
	"اسطبل":{"wood":35},
	"بندر و اسکله":{"wood":45,"stone":15}
}
const BUILDING_REQUIREMENTS := {
	"آسیاب":["مزرعه"],
	"نانوایی":["آسیاب"],
	"پادگان":["خانه"],
	"میدان تیراندازی":["پادگان"],
	"کارگاه آهنگری":["معدن آهن"],
	"معدن آهن":["معدن سنگ"],
	"آغل دام":["مزرعه"],
	"کارگاه کمان‌سازی":["بازار"],
	"کارگاه نیزه‌سازی":["بازار"],
	"کارگاه زره‌سازی":["کارگاه آهنگری"],
	"اسطبل":["مزرعه"],
	"بندر و اسکله":["بازار"]
}
const WORKER_REQUIREMENTS := {
	"چوب‌بُر":"کلبه چوب‌بُر",
	"سنگ‌بُر":"معدن سنگ",
	"معدن‌کار":"معدن آهن",
	"کشاورز":"مزرعه",
	"آسیابان":"آسیاب",
	"نانوا":"نانوایی",
	"آهنگر":"کارگاه آهنگری",
	"تاجر":"بازار",
	"کشیش":"کلیسا",
	"ملوان":"بندر و اسکله"
}
const WORKER_COST := {"food":2}
const UNIT_COSTS := {
	"نیزه‌دار":{"gold":5,"food":2},
	"کماندار":{"gold":8,"food":2},
	"کماندار پولادی":{"gold":12,"food":3},
	"شمشیرزن":{"gold":12,"food":3},
	"گرزدار":{"gold":7,"food":2},
	"نیزه‌دار عرب":{"gold":7,"food":2},
	"کماندار عرب":{"gold":10,"food":2},
	"سواره‌نظام":{"gold":18,"food":4},
	"شوالیه":{"gold":25,"food":5},
	"مهندس محاصره":{"gold":15,"food":3},
	"آتش‌انداز":{"gold":20,"food":3},
	"فرمانده":{"gold":30,"food":4}
}
const ANIMAL_COSTS := {
	"گوسفند":{"gold":8,"food":5},
	"گاو":{"gold":14,"food":8},
	"خوک":{"gold":10,"food":5},
	"اسب":{"gold":18,"food":8},
	"مرغ":{"gold":4,"food":2}
}
var resources: Dictionary = {"wood":120,"food":80,"stone":60,"gold":35,"wheat":0,"flour":0,"bread":0,"wool":0,"milk":0,"eggs":0,"leather":0,"iron":0,"tools":0,"weapons":0,"armor":0}
var building_placements: Array[Dictionary] = []
var buildings: Dictionary = {"قلعه و دژ":1,"خانه":2,"کلبه چوب‌بُر":1,"مزرعه":1,"بازار":1,"پادگان":1}
var workers: Dictionary = {"دهقان":2,"چوب‌بُر":1,"کشاورز":1}
var army: Dictionary = {"شوالیه":2}
var animals: Dictionary = {"گوسفند":2,"گاو":1}
var farms: int = 1
var sheep: int = 2
var cows: int = 1
var pigs: int = 0
var horses: int = 0
var chickens: int = 0
var ships: int = 0
var ship_types: Dictionary = {"تجاری": 0, "ماهیگیری": 0, "جنگی": 0}
var passengers: int = 0
var ship_capacity: int = 8
var population: int = 6
var housing_capacity: int = 12
var tax_rate: int = 0
var popularity: int = 50
var production_clock: float = 0.0
var day_clock: float = 0.0
var trade_route_clock: float = 0.0
var trade_route_active: bool = false
var worker_priority: Dictionary = {"کشاورز":1,"چوب‌بُر":1,"سنگ‌بُر":1,"آسیابان":1,"نانوا":1}
var game_day: int = 1
var days_without_food: int = 0
var growth_clock_days: int = 0
var season_index: int = 0
var raid_cooldown_days: int = 0
var raid_losses: int = 0
var animal_breeding_days: int = 0
var last_raid_report: String = "قلمرو در آرامش است."

func _process(delta: float) -> void:
	production_clock += delta
	day_clock += delta
	if trade_route_active:
		trade_route_clock += delta
		if trade_route_clock >= 30.0:
			trade_route_clock = fmod(trade_route_clock,30.0)
			process_trade_route()
	if production_clock >= 10.0:
		production_clock = fmod(production_clock, 10.0)
		_produce_resources()
	if day_clock >= 60.0:
		day_clock = fmod(day_clock, 60.0)
		_advance_day()

func _produce_resources() -> void:
	var farms_count := int(buildings.get("مزرعه", farms))
	var farmer_count := int(workers.get("کشاورز", 0))
	var season_yield := 0.75 if season_index == 3 else (1.15 if season_index == 1 else 1.0)
	var wheat_gain := int(round(float(farms_count + _prioritized_workers("کشاورز", farmer_count)) * season_yield))
	resources["wheat"] = int(resources.get("wheat",0)) + wheat_gain
	var food_gain := farmer_count + int(animals.get("گوسفند", sheep)) + int(animals.get("گاو", cows)) * 2 + int(animals.get("مرغ", chickens))
	var miller_count := int(workers.get("آسیابان",0))
	if miller_count > 0 and int(buildings.get("آسیاب",0)) > 0:
		var milled := mini(int(resources.get("wheat",0)),miller_count)
		resources["wheat"] = int(resources.get("wheat",0)) - milled
		resources["flour"] = int(resources.get("flour",0)) + milled
	var baker_count := int(workers.get("نانوا",0))
	if baker_count > 0 and int(buildings.get("نانوایی",0)) > 0:
		var baked := mini(int(resources.get("flour",0)),baker_count)
		resources["flour"] = int(resources.get("flour",0)) - baked
		resources["bread"] = int(resources.get("bread",0)) + baked
		food_gain += baked
	resources["wool"] = int(resources.get("wool",0)) + int(animals.get("گوسفند",sheep))
	resources["milk"] = int(resources.get("milk",0)) + int(animals.get("گاو",cows))
	resources["eggs"] = int(resources.get("eggs",0)) + int(animals.get("مرغ",chickens))
	var wood_gain := _prioritized_workers("چوب‌بُر", int(workers.get("چوب‌بُر", 0)))
	var stone_gain := _prioritized_workers("سنگ‌بُر", int(workers.get("سنگ‌بُر", 0)))
	var iron_gain := int(workers.get("معدن‌کار",0))
	var gold_gain := int(workers.get("تاجر", 0))
	resources["stone"] = int(resources.get("stone",0)) + stone_gain
	resources["iron"] = int(resources.get("iron",0)) + iron_gain
	resources["gold"] = int(resources.get("gold",0)) + gold_gain
	resources["food"] = int(resources.get("food",0)) + food_gain
	resources["wood"] = int(resources.get("wood",0)) + wood_gain
	var smiths := int(workers.get("آهنگر",0))
	var craft_tools := mini(smiths, mini(int(resources.get("iron",0)), int(resources.get("wood",0)) / 2))
	if craft_tools > 0:
		resources["iron"] = int(resources.iron) - craft_tools
		resources["wood"] = int(resources.wood) - craft_tools * 2
		resources["tools"] = int(resources.get("tools",0)) + craft_tools
	var craft_weapons := mini(maxi(0, smiths - craft_tools), mini(int(resources.get("iron",0)), int(resources.get("wood",0))))
	if craft_weapons > 0:
		resources["iron"] = int(resources.iron) - craft_weapons
		resources["wood"] = int(resources.wood) - craft_weapons
		resources["weapons"] = int(resources.get("weapons",0)) + craft_weapons
	_clamp_resources_to_storage()
	state_changed.emit()

func _prioritized_workers(role: String, count: int) -> int:
	var priority := clampi(int(worker_priority.get(role,1)),0,3)
	if priority == 0:
		return 0
	return int(round(float(count) * (0.5 + float(priority) * 0.5)))

func _advance_day() -> void:
	game_day += 1
	season_index = int((game_day - 1) / 30) % 4
	if raid_cooldown_days > 0:
		raid_cooldown_days -= 1
	var herd_size := 0
	for animal_count in animals.values():
		herd_size += int(animal_count)
	var animal_feed := int(ceil(float(herd_size) * 0.18))
	if int(resources.get("food",0)) >= animal_feed:
		resources["food"] = int(resources.get("food",0)) - animal_feed
	else:
		var shortage := animal_feed - int(resources.get("food",0))
		resources["food"] = 0
		if shortage >= 2:
			for animal_name in animals.keys():
				if int(animals[animal_name]) > 0:
					animals[animal_name] = int(animals[animal_name]) - 1
					break
			_sync_legacy_animals()
	if int(buildings.get("آغل دام",0)) > 0 and int(resources.get("food",0)) > 0:
		animal_breeding_days += 1
		if animal_breeding_days >= 7:
			var breedable := ["گوسفند","گاو","خوک","مرغ"]
			var selected_animal: String = breedable[(game_day + season_index) % breedable.size()]
			animals[selected_animal] = int(animals.get(selected_animal,0)) + 1
			_sync_legacy_animals()
			animal_breeding_days = 0
	else:
		animal_breeding_days = 0
	var food_need := maxi(1, int(ceil(float(population) * 0.35)))
	var available_food := int(resources.get("food",0))
	if available_food >= food_need:
		resources["food"] = available_food - food_need
		days_without_food = 0
		popularity = mini(100, popularity + 2)
	else:
		resources["food"] = 0
		days_without_food += 1
		popularity = maxi(0, popularity - 8)
		if days_without_food >= 3 and population > 1:
			population -= 1
			days_without_food = 0
	if popularity >= 75 and population < housing_capacity and int(resources.get("food",0)) >= food_need * 2:
		growth_clock_days += 1
		if growth_clock_days >= 3:
			population += 1
			workers["شهروند"] = int(workers.get("شهروند",0)) + 1
			growth_clock_days = 0
	else:
		growth_clock_days = 0
	if int(buildings.get("چاه",0)) > 0 and int(buildings.get("کلیسا",0)) > 0:
		popularity = mini(100,popularity + 2)
	if int(buildings.get("مسافرخانه",0)) > 0 and int(resources.get("food",0)) > 0:
		resources["gold"] = int(resources.get("gold",0)) + int(buildings["مسافرخانه"])
	if tax_rate > 0:
		resources["gold"] = int(resources.get("gold",0)) + tax_rate * maxi(1, int(population / 10))
		popularity = maxi(0, popularity - maxi(0, tax_rate - 1))
	elif popularity < 100:
		popularity = mini(100, popularity + 1)
	_clamp_resources_to_storage()
	state_changed.emit()

func storage_capacity(resource: String) -> int:
	var warehouse_count := int(buildings.get("انبار",0))
	var granary_count := int(buildings.get("انبار غذا",0))
	if resource in ["food","wheat","flour","bread"]:
		return 180 + granary_count * 220 + warehouse_count * 80
	return 250 + warehouse_count * 220

func _clamp_resources_to_storage() -> void:
	for key in resources.keys():
		resources[key] = clampi(int(resources[key]),0,storage_capacity(str(key)))

func _can_pay(cost: Dictionary) -> bool:
	for key in cost:
		if int(resources.get(key,0)) < int(cost[key]):
			return false
	return true

func _pay(cost: Dictionary) -> void:
	for key in cost:
		resources[key] = int(resources.get(key,0)) - int(cost[key])

func build_structure(name: String) -> bool:
	if not BUILDING_COSTS.has(name):
		return false
	var cost: Dictionary = BUILDING_COSTS[name]
	for required in BUILDING_REQUIREMENTS.get(name, []):
		if int(buildings.get(required, 0)) <= 0:
			return false
	if not _can_pay(cost):
		return false
	_pay(cost)
	buildings[name] = int(buildings.get(name,0)) + 1
	if name == "مزرعه":
		farms = int(buildings[name])
	if name == "خانه":
		housing_capacity += 4
	if name == "قلعه و دژ":
		housing_capacity += 4
	state_changed.emit()
	return true

func hire_worker(role: String) -> bool:
	if role not in ["شهروند","دهقان","چوب‌بُر","سنگ‌بُر","معدن‌کار","کشاورز","آسیابان","نانوا","آهنگر","تاجر","کشیش","ملوان"]:
		return false
	if population >= housing_capacity:
		return false
	var required_building: String = WORKER_REQUIREMENTS.get(role, "")
	if not required_building.is_empty() and int(buildings.get(required_building, 0)) <= 0:
		return false
	if not _can_pay(WORKER_COST):
		return false
	_pay(WORKER_COST)
	workers[role] = int(workers.get(role,0)) + 1
	population += 1
	state_changed.emit()
	return true

func recruit_unit(name: String) -> bool:
	if not UNIT_COSTS.has(name) or int(buildings.get("پادگان",0)) <= 0:
		return false
	if population >= housing_capacity:
		return false
	if name in ["سواره‌نظام","شوالیه"] and (int(buildings.get("اسطبل",0)) <= 0 or int(animals.get("اسب",0)) <= 0):
		return false
	if name in ["کماندار","کماندار پولادی","کماندار عرب"] and int(buildings.get("میدان تیراندازی",0)) <= 0:
		return false
	var cost: Dictionary = UNIT_COSTS[name]
	if not _can_pay(cost):
		return false
	_pay(cost)
	army[name] = int(army.get(name,0)) + 1
	population += 1
	state_changed.emit()
	return true

func buy_animal(name: String) -> bool:
	if not ANIMAL_COSTS.has(name):
		return false
	if name == "اسب" and int(buildings.get("اسطبل",0)) <= 0:
		return false
	if name != "اسب" and int(buildings.get("مزرعه",0)) <= 0:
		return false
	var cost: Dictionary = ANIMAL_COSTS[name]
	if not _can_pay(cost):
		return false
	_pay(cost)
	animals[name] = int(animals.get(name,0)) + 1
	_sync_legacy_animals()
	state_changed.emit()
	return true

func _sync_legacy_animals() -> void:
	sheep = int(animals.get("گوسفند",0))
	cows = int(animals.get("گاو",0))
	pigs = int(animals.get("خوک",0))
	horses = int(animals.get("اسب",0))
	chickens = int(animals.get("مرغ",0))

func register_building_placement(name: String, position: Vector3) -> void:
	building_placements.append({"name":name,"x":position.x,"z":position.z})
	state_changed.emit()

func resolve_raid(enemy_strength: int) -> Dictionary:
	if raid_cooldown_days > 0:
		return {"success":false,"message":"گزارش دیده‌بانی: هنوز زمان یورش بعدی نرسیده."}
	var defense := int(buildings.get("برج نگهبانی",0)) * 8 + int(buildings.get("دیوار و دروازه",0)) * 5 + int(ship_types.get("جنگی", 0)) * 10
	for unit_name in army.keys():
		var unit_power := 3
		if unit_name in ["کماندار پولادی","شمشیرزن","سواره‌نظام","شوالیه","فرمانده"]:
			unit_power = 6
		elif unit_name in ["مهندس محاصره","آتش‌انداز"]:
			unit_power = 5
		defense += int(army[unit_name]) * unit_power
	var threat := maxi(1,enemy_strength)
	var won := defense >= threat
	var gold_loss := 0
	var food_loss := 0
	if won:
		resources["gold"] = int(resources.get("gold",0)) + threat
		popularity = mini(100,popularity + 3)
		last_raid_report = "دفاع موفق! نیروهای قلمرو مهاجمان را عقب راندند."
	else:
		gold_loss = mini(int(resources.get("gold",0)),threat * 2)
		food_loss = mini(int(resources.get("food",0)),threat * 3)
		resources["gold"] = int(resources.get("gold",0)) - gold_loss
		resources["food"] = int(resources.get("food",0)) - food_loss
		raid_losses += 1
		popularity = maxi(0,popularity - 10)
		last_raid_report = "یورش دشمن خسارت زد؛ خزانه و آذوقه کاهش یافت."
	raid_cooldown_days = 5
	_clamp_resources_to_storage()
	state_changed.emit()
	return {"success":won,"message":last_raid_report,"gold_loss":gold_loss,"food_loss":food_loss,"defense":defense,"threat":threat}

func resolve_battle_result(won: bool, enemy_strength: int) -> Dictionary:
	if raid_cooldown_days > 0:
		return {"success":false,"message":"گزارش دیده‌بانی: هنوز زمان یورش بعدی نرسیده."}
	var threat := maxi(1, enemy_strength)
	var gold_loss := 0
	var food_loss := 0
	if won:
		resources["gold"] = int(resources.get("gold",0)) + threat
		popularity = mini(100, popularity + 3)
		last_raid_report = "دفاع موفق! نیروهای قلمرو مهاجمان را عقب راندند."
	else:
		gold_loss = mini(int(resources.get("gold",0)), threat * 2)
		food_loss = mini(int(resources.get("food",0)), threat * 3)
		resources["gold"] = int(resources.get("gold",0)) - gold_loss
		resources["food"] = int(resources.get("food",0)) - food_loss
		raid_losses += 1
		popularity = maxi(0, popularity - 10)
		last_raid_report = "یورش دشمن خسارت زد؛ خزانه و آذوقه کاهش یافت."
	raid_cooldown_days = 5
	_clamp_resources_to_storage()
	state_changed.emit()
	return {"success":won,"message":last_raid_report,"gold_loss":gold_loss,"food_loss":food_loss,"threat":threat}

func season_name() -> String:
	return ["بهار","تابستان","پاییز","زمستان"][season_index]

func set_tax_rate(value: int) -> void:
	tax_rate = clampi(value,0,5)
	state_changed.emit()

func set_worker_priority(role: String, priority: int) -> bool:
	if role not in ["کشاورز","چوب‌بُر","سنگ‌بُر","آسیابان","نانوا"]:
		return false
	worker_priority[role] = clampi(priority,0,3)
	state_changed.emit()
	return true

func set_trade_route_active(active: bool) -> bool:
	if active and (ships <= 0 or int(buildings.get("بندر و اسکله",0)) <= 0):
		return false
	trade_route_active = active
	trade_route_clock = 0.0
	state_changed.emit()
	return true

func process_trade_route() -> bool:
	if not trade_route_active or ships <= 0 or int(buildings.get("بندر و اسکله",0)) <= 0:
		return false
	if int(resources.get("food",0)) < 2:
		trade_route_active = false
		state_changed.emit()
		return false
	resources["food"] = int(resources.get("food",0)) - 2
	resources["gold"] = int(resources.get("gold",0)) + 8
	resources["food"] = int(resources.get("food",0)) + int(ship_types.get("ماهیگیری", 0)) * 4
	_clamp_resources_to_storage()
	state_changed.emit()
	return true

func gather_wood(amount: int = 10) -> void:
	resources["wood"] = int(resources.get("wood",0)) + maxi(1,amount)
	_clamp_resources_to_storage()
	state_changed.emit()

func build_farm() -> bool:
	return build_structure("مزرعه")

func buy_sheep() -> bool:
	return buy_animal("گوسفند")

func build_ship() -> bool:
	if not _can_pay({"wood":45,"stone":15}) or int(buildings.get("بندر و اسکله",0)) <= 0:
		return false
	_pay({"wood":45,"stone":15})
	ships += 1
	ship_types["تجاری"] = int(ship_types.get("تجاری", 0)) + 1
	state_changed.emit()
	return true

func build_special_ship(kind: String) -> bool:
	if kind not in ["ماهیگیری", "جنگی"] or int(buildings.get("بندر و اسکله", 0)) <= 0:
		return false
	var cost := {"wood": 32, "gold": 5} if kind == "ماهیگیری" else {"wood": 55, "iron": 8, "gold": 12}
	if not _can_pay(cost):
		return false
	_pay(cost)
	ships += 1
	ship_types[kind] = int(ship_types.get(kind, 0)) + 1
	state_changed.emit()
	return true

func trade_wood_for_gold() -> bool:
	if not _can_pay({"wood":20}) or int(buildings.get("بازار",0)) <= 0: return false
	_pay({"wood":20})
	resources["gold"] = int(resources.get("gold",0)) + 5
	state_changed.emit()
	return true

func trade_food_for_gold() -> bool:
	if not _can_pay({"food":20}) or int(buildings.get("بازار",0)) <= 0: return false
	_pay({"food":20})
	resources["gold"] = int(resources.get("gold",0)) + 5
	state_changed.emit()
	return true

func board_passenger() -> bool:
	if ships <= 0 or passengers >= ships * ship_capacity: return false
	passengers += 1
	state_changed.emit()
	return true

func disembark_passenger() -> bool:
	if passengers <= 0: return false
	passengers -= 1
	state_changed.emit()
	return true

func save_game() -> bool:
	var payload := {
		"version":SAVE_VERSION,"resources":resources,"buildings":buildings,"building_placements":building_placements,
		"workers":workers,"worker_priority":worker_priority,"army":army,"animals":animals,"farms":farms,
		"sheep":sheep,"cows":cows,"pigs":pigs,"horses":horses,
		"chickens":chickens,"ships":ships,"ship_types":ship_types,"passengers":passengers,
		"population":population,"housing_capacity":housing_capacity,"tax_rate":tax_rate,"popularity":popularity,"game_day":game_day,"days_without_food":days_without_food,"growth_clock_days":growth_clock_days,"season_index":season_index,"raid_cooldown_days":raid_cooldown_days,"raid_losses":raid_losses,"animal_breeding_days":animal_breeding_days,"trade_route_active":trade_route_active
	}
	var file := FileAccess.open(SAVE_PATH,FileAccess.WRITE)
	if file == null: return false
	file.store_string(JSON.stringify(payload))
	return file.get_error() == OK

func load_game() -> bool:
	if not FileAccess.file_exists(SAVE_PATH): return false
	var file := FileAccess.open(SAVE_PATH,FileAccess.READ)
	if file == null: return false
	var parsed: Variant = JSON.parse_string(file.get_as_text())
	if typeof(parsed) != TYPE_DICTIONARY: return false
	resources = parsed.get("resources",resources)
	buildings = parsed.get("buildings",buildings)
	building_placements.clear()
	for saved_placement in parsed.get("building_placements",[]):
		if typeof(saved_placement) == TYPE_DICTIONARY:
			building_placements.append(saved_placement)
	workers = parsed.get("workers",workers)
	worker_priority = parsed.get("worker_priority",worker_priority)
	trade_route_active = bool(parsed.get("trade_route_active",false))
	army = parsed.get("army",army)
	animals = parsed.get("animals",animals)
	farms = int(parsed.get("farms",buildings.get("مزرعه",farms)))
	# The animal dictionary is the canonical roster; rebuild legacy counters from it.
	_sync_legacy_animals()
	ships = int(parsed.get("ships",ships))
	ship_types = parsed.get("ship_types", {"تجاری": ships, "ماهیگیری": 0, "جنگی": 0})
	ships = maxi(ships, int(ship_types.get("تجاری", 0)) + int(ship_types.get("ماهیگیری", 0)) + int(ship_types.get("جنگی", 0)))
	passengers = clampi(int(parsed.get("passengers",passengers)),0,ships*ship_capacity)
	population = maxi(0,int(parsed.get("population",population)))
	housing_capacity = maxi(population,int(parsed.get("housing_capacity",housing_capacity)))
	tax_rate = clampi(int(parsed.get("tax_rate",tax_rate)),0,5)
	popularity = clampi(int(parsed.get("popularity",popularity)),0,100)
	game_day = maxi(1,int(parsed.get("game_day",game_day)))
	days_without_food = clampi(int(parsed.get("days_without_food",0)),0,2)
	growth_clock_days = clampi(int(parsed.get("growth_clock_days",0)),0,2)
	season_index = clampi(int(parsed.get("season_index",0)),0,3)
	raid_cooldown_days = clampi(int(parsed.get("raid_cooldown_days",0)),0,5)
	raid_losses = maxi(0,int(parsed.get("raid_losses",0)))
	animal_breeding_days = clampi(int(parsed.get("animal_breeding_days",0)),0,6)
	_clamp_resources_to_storage()
	state_changed.emit()
	return true
