extends Node
## Persistent player-facing systems: hunting, crafting, diplomacy, exploration and quests.
const SAVE_PATH := "user://shahanshah_kingdom_systems.json"
var settlement: Node
var discovered_regions: Array[String] = ["جنگل‌های شاهی"]
var relations: Dictionary = {"اتحاد شمال": 0, "امارت ساحلی": 0, "قبیله کوهستان": 0}
var completed_quests: Array[String] = []
var quest_progress: Dictionary = {"شکارچی ماهر": 0, "بازرگان جوان": 0, "کاوشگر": 0}
var active_quests: Array[String] = ["شکارچی ماهر", "بازرگان جوان", "کاوشگر"]
var trophies: Dictionary = {"meat": 0, "hide": 0, "rare_relics": 0}

func setup(simulation: Node) -> void:
	settlement = simulation

func hunt(species: String) -> Dictionary:
	if settlement == null:
		return {"ok": false, "message": "سامانه قلمرو آماده نیست."}
	var rewards := {"گوزن": {"food": 14, "leather": 3}, "خرگوش": {"food": 5, "leather": 1}, "گراز وحشی": {"food": 18, "leather": 4}, "روباه": {"food": 7, "leather": 2}, "مارموت": {"food": 4, "leather": 1}}
	if not rewards.has(species):
		return {"ok": false, "message": "این گونه در دفتر شکار ثبت نشده است."}
	if not _can_access_species(species):
		return {"ok": false, "message": "برای شکار این گونه ابتدا منطقه زیستگاهش را کشف کنید."}
	if int(settlement.resources.get("tools", 0)) < 1 and int(settlement.resources.get("weapons", 0)) < 1:
		return {"ok": false, "message": "برای شکار به ابزار یا سلاح نیاز دارید."}
	if int(settlement.resources.get("food", 0)) < 1:
		return {"ok": false, "message": "آذوقه کافی برای گروه شکار ندارید."}
	settlement.resources["food"] = int(settlement.resources.food) - 1
	var loot: Dictionary = rewards[species]
	for resource in loot:
		settlement.resources[resource] = int(settlement.resources.get(resource, 0)) + int(loot[resource])
	trophies.meat = int(trophies.meat) + int(loot.food)
	trophies.hide = int(trophies.hide) + int(loot.leather)
	_add_quest_progress("شکارچی ماهر", 1)
	settlement._clamp_resources_to_storage()
	settlement.state_changed.emit()
	return {"ok": true, "message": "شکار موفق: %s | گوشت %d، پوست %d" % [species, int(loot.food), int(loot.leather)]}

func _can_access_species(species: String) -> bool:
	if species in ["گوزن", "خرگوش", "روباه", "مارموت"]:
		return "جنگل‌های شاهی" in discovered_regions
	return "دشت‌های دوردست" in discovered_regions

func craft_equipment(kind: String) -> Dictionary:
	if settlement == null:
		return {"ok": false, "message": "سامانه قلمرو آماده نیست."}
	var recipes := {
		"ابزار": {"cost": {"iron": 2, "wood": 2}, "output": "tools", "amount": 1, "building": "کارگاه آهنگری"},
		"سلاح": {"cost": {"iron": 3, "wood": 2}, "output": "weapons", "amount": 1, "building": "کارگاه آهنگری"},
		"زره": {"cost": {"iron": 4, "leather": 2}, "output": "armor", "amount": 1, "building": "کارگاه زره‌سازی"}
	}
	if not recipes.has(kind):
		return {"ok": false, "message": "دستور ساخت ناشناخته است."}
	var recipe: Dictionary = recipes[kind]
	if int(settlement.buildings.get(str(recipe.building), 0)) <= 0:
		return {"ok": false, "message": "ساختمان موردنیاز برای این ساخت وجود ندارد."}
	for resource in recipe.cost:
		if int(settlement.resources.get(resource, 0)) < int(recipe.cost[resource]):
			return {"ok": false, "message": "مواد اولیه کافی نیست."}
	for resource in recipe.cost:
		settlement.resources[resource] = int(settlement.resources[resource]) - int(recipe.cost[resource])
	settlement.resources[recipe.output] = int(settlement.resources.get(recipe.output, 0)) + int(recipe.amount)
	settlement._clamp_resources_to_storage()
	settlement.state_changed.emit()
	return {"ok": true, "message": "%s ساخته شد." % kind}

func negotiate(faction: String, action: String) -> Dictionary:
	if settlement == null:
		return {"ok": false, "message": "سامانه قلمرو آماده نیست."}
	if not relations.has(faction):
		return {"ok": false, "message": "این قدرت سیاسی شناخته‌شده نیست."}
	var delta := 0
	match action:
		"هدیه":
			if int(settlement.resources.get("gold", 0)) < 12:
				return {"ok": false, "message": "برای هدیه به ۱۲ طلا نیاز دارید."}
			settlement.resources["gold"] = int(settlement.resources.gold) - 12
			delta = 12
		"پیمان":
			if int(relations[faction]) < 35:
				return {"ok": false, "message": "برای پیمان، رابطه باید دست‌کم ۳۵ باشد."}
			delta = 5
		"تجارت":
			if int(settlement.resources.get("food", 0)) < 5:
				return {"ok": false, "message": "برای هیئت تجاری ۵ غذا نیاز دارید."}
			settlement.resources["food"] = int(settlement.resources.food) - 5
			delta = 8
			_add_quest_progress("بازرگان جوان", 1)
		_:
			return {"ok": false, "message": "فرمان دیپلماتیک نامعتبر است."}
	relations[faction] = clampi(int(relations[faction]) + delta, -100, 100)
	settlement.state_changed.emit()
	return {"ok": true, "message": "رابطه با %s اکنون %d است." % [faction, int(relations[faction])]}

func explore(region: String) -> Dictionary:
	if settlement == null:
		return {"ok": false, "message": "سامانه قلمرو آماده نیست."}
	var costs := {"جزیره زمرد": {"gold": 18, "food": 12}, "دشت‌های دوردست": {"gold": 12, "food": 8}, "سواحل جنوبی": {"gold": 15, "food": 10}}
	if not costs.has(region):
		return {"ok": false, "message": "این منطقه روی نقشه دریایی/زمینی ثبت نشده است."}
	if region in discovered_regions:
		return {"ok": false, "message": "این منطقه قبلاً کشف شده است."}
	if settlement.ships <= 0 or int(settlement.buildings.get("بندر و اسکله", 0)) <= 0:
		return {"ok": false, "message": "اکتشاف دوردست به بندر و دست‌کم یک کشتی نیاز دارد."}
	var cost: Dictionary = costs[region]
	for resource in cost:
		if int(settlement.resources.get(resource, 0)) < int(cost[resource]):
			return {"ok": false, "message": "آذوقه یا طلا برای سفر کافی نیست."}
	for resource in cost:
		settlement.resources[resource] = int(settlement.resources[resource]) - int(cost[resource])
	discovered_regions.append(region)
	if region == "جزیره زمرد":
		settlement.resources["rare_relics"] = int(settlement.resources.get("rare_relics", 0)) + 1
		trophies.rare_relics = int(trophies.rare_relics) + 1
	_add_quest_progress("کاوشگر", 1)
	settlement._clamp_resources_to_storage()
	settlement.state_changed.emit()
	return {"ok": true, "message": "منطقه «%s» کشف شد و به نقشه قلمرو افزوده شد." % region}

func claim_quest(name: String) -> Dictionary:
	if name not in active_quests:
		return {"ok": false, "message": "این مأموریت فعال نیست."}
	if int(quest_progress.get(name, 0)) < _quest_target(name):
		return {"ok": false, "message": "شرط مأموریت هنوز تکمیل نشده است."}
	if name in completed_quests:
		return {"ok": false, "message": "پاداش این مأموریت قبلاً دریافت شده است."}
	completed_quests.append(name)
	match name:
		"شکارچی ماهر":
			settlement.resources["gold"] = int(settlement.resources.get("gold", 0)) + 15
		"بازرگان جوان":
			settlement.resources["gold"] = int(settlement.resources.get("gold", 0)) + 20
		"کاوشگر":
			settlement.resources["food"] = int(settlement.resources.get("food", 0)) + 18
	settlement._clamp_resources_to_storage()
	settlement.state_changed.emit()
	return {"ok": true, "message": "مأموریت «%s» تکمیل شد و پاداش دریافت شد." % name}

func _quest_target(name: String) -> int:
	return 1 if name == "کاوشگر" else 3

func _add_quest_progress(name: String, amount: int) -> void:
	if active_quests.has(name) and not completed_quests.has(name):
		quest_progress[name] = int(quest_progress.get(name, 0)) + amount

func save_state() -> bool:
	var payload := {"regions": discovered_regions, "relations": relations, "completed_quests": completed_quests, "quest_progress": quest_progress, "active_quests": active_quests, "trophies": trophies}
	var file := FileAccess.open(SAVE_PATH, FileAccess.WRITE)
	if file == null:
		return false
	file.store_string(JSON.stringify(payload))
	return file.get_error() == OK

func load_state() -> bool:
	if not FileAccess.file_exists(SAVE_PATH):
		return false
	var file := FileAccess.open(SAVE_PATH, FileAccess.READ)
	if file == null:
		return false
	var parsed: Variant = JSON.parse_string(file.get_as_text())
	if typeof(parsed) != TYPE_DICTIONARY:
		return false
	discovered_regions.clear()
	for region in parsed.get("regions", ["جنگل‌های شاهی"]):
		discovered_regions.append(str(region))
	relations = parsed.get("relations", relations)
	completed_quests = parsed.get("completed_quests", completed_quests)
	quest_progress = parsed.get("quest_progress", quest_progress)
	active_quests = parsed.get("active_quests", active_quests)
	trophies = parsed.get("trophies", trophies)
	return true
