extends Node
signal state_changed
signal story_event(message: String)

const SAVE_PATH := "user://shahanshah_survival.json"
const MAX_CARRY := 80
const RECIPES := {
	"تبر سنگی":{"cost":{"wood":3,"stone":3,"fiber":2},"output":"stone_axe","amount":1},
	"کلنگ سنگی":{"cost":{"wood":3,"stone":4,"fiber":2},"output":"stone_pickaxe","amount":1},
	"نیزه شکار":{"cost":{"wood":3,"stone":2,"fiber":1},"output":"hunting_spear","amount":1},
	"کمان ساده":{"cost":{"wood":4,"fiber":3},"output":"simple_bow","amount":1},
	"تیر":{"cost":{"wood":1,"stone":1,"fiber":1},"output":"arrows","amount":5},
	"مشعل":{"cost":{"wood":2,"fiber":2},"output":"torch","amount":2},
	"بانداژ":{"cost":{"herbs":2,"fiber":1},"output":"bandage","amount":1},
	"پادزهر":{"cost":{"herbs":3,"mushrooms":1},"output":"antidote","amount":1},
	"شنل گرم":{"cost":{"hide":4,"fiber":3},"output":"warm_cloak","amount":1},
	"چادر":{"cost":{"wood":4,"fiber":5,"hide":2},"output":"tent","amount":1},
	"کیت آتش":{"cost":{"wood":3,"stone":2},"output":"campfire_kit","amount":1},
	"چوب ماهیگیری":{"cost":{"wood":3,"fiber":2},"output":"fishing_rod","amount":1},
	"پخت ماهی":{"cost":{"fish":1,"wood":1},"output":"food","amount":2},
	"شمشیر آهنی":{"cost":{"iron_ore":2,"wood":1,"fiber":1},"output":"iron_sword","amount":1},
	"زره آهنی":{"cost":{"iron_ore":4,"hide":2},"output":"iron_armor","amount":1},
	"قمقمه":{"cost":{"leather":2,"fiber":2},"output":"waterskin","amount":1}
}
const STORY_CHAPTERS := [
	{"id":"prologue","title":"بازماندهٔ تاج","objective":"ویرانه‌های نخستین شاه را پیدا کن","story":"تاج پادشاهی شکسته است و پایتخت در سکوت فرو رفته. روی سنگ‌نوشته‌ها نام پیمانی ممنوعه دیده می‌شود."},
	{"id":"crystal_cave","title":"زمزمهٔ سنگ","objective":"غار بلور را کشف کن","story":"بلورهای غار خاطرات آخرین نگهبانان را بازتاب می‌دهند؛ سه مُهر باستانی برای بستن شکاف لازم است."},
	{"id":"ember_core","title":"قلب آتش","objective":"به دهانهٔ آتشفشان برس و فرقه خاکستر را شکست بده","story":"فرقه خاکستر از آتش کوه نیرو می‌گیرد. هسته آذرین تنها راه خاموش کردن شعله‌های نفرین‌شده است."},
	{"id":"silent_marsh","title":"نفس مرداب","objective":"سه گیاه دارویی از مرداب جمع کن","story":"سم مرداب در رگ‌های نگهبانان باستانی جاری است. گیاهان سپید تنها پادزهر این تباهی‌اند."},
	{"id":"frozen_crown","title":"تاج یخ","objective":"قلهٔ برفی را با شنل گرم کشف کن","story":"در بلندترین قله، تکه‌ای از تاج یخ‌زده پنهان است؛ آخرین نشانه پیش از بازگشت به پایتخت."},
	{"id":"last_oath","title":"سوگند آخر","objective":"به ویرانه‌ها بازگرد و نگهبان پیمان را شکست بده","story":"حقیقت آشکار می‌شود: پادشاه برای مهار موجودی که زیر پایتخت خوابیده، خود را قربانی کرد. اکنون نگهبان آخر باید شکست بخورد."}
]
var health := 100.0
var hunger := 100.0
var thirst := 100.0
var stamina := 100.0
var warmth := 100.0
var expedition_active := false
var camp_deployed := false
var camp_position := Vector3.ZERO
var inventory: Dictionary = {"food":8,"water":8,"wood":0,"stone":0,"fiber":0,"herbs":0,"mushrooms":0,"hide":0,"leather":0,"stone_axe":0,"stone_pickaxe":0,"hunting_spear":0,"simple_bow":0,"arrows":0,"torch":0,"bandage":1,"antidote":0,"warm_cloak":0,"tent":0,"campfire_kit":0,"waterskin":0,"fish":0,"fishing_rod":0,"iron_ore":0,"crystal":0,"iron_sword":0,"iron_armor":0}
var discovered_regions: Array[String] = ["دره پادشاهی"]
var visited_pois: Array[String] = []
var current_chapter := 0
var campaign_completed := false
var final_guardian_defeated := false
var defeated_camps: Array[String] = []
var survival_clock := 0.0
var last_region := ""
var last_biome := ""
var nearby_resources: Dictionary = {}
var resource_nodes: Array = []
var status_message := "برای آغاز بقا، گروهی را به سفر اعزام کن."

func begin_expedition() -> Dictionary:
	if expedition_active:
		return {"ok":false,"message":"گروه هم‌اکنون در سفر است."}
	expedition_active = true
	status_message = "گروه اعزام شد؛ مراقب آب، غذا و شرایط اقلیمی باش."
	story_event.emit(status_message)
	state_changed.emit()
	return {"ok":true,"message":status_message}

func end_expedition() -> Dictionary:
	expedition_active = false
	camp_deployed = false
	status_message = "گروه به اردوگاه بازگشت."
	state_changed.emit()
	return {"ok":true,"message":status_message}

func update_expedition(delta: float, position: Vector3, biome: String, region: String, moving: bool, available_nodes: Array = []) -> void:
	if not expedition_active:
		return
	survival_clock += delta
	last_biome = biome
	resource_nodes = available_nodes
	nearby_resources.clear()
	for i in range(resource_nodes.size()):
		var node: Dictionary = resource_nodes[i]
		if int(node.get("amount",0)) > 0 and position.distance_to(node.get("position",Vector3.ZERO)) <= 10.0:
			nearby_resources[str(node.get("resource",""))] = i
	if region != last_region:
		last_region = region
		if region not in discovered_regions:
			discovered_regions.append(region)
			status_message = "منطقهٔ تازه کشف شد: " + region
			story_event.emit(status_message)
		_check_region_objective(region)
	if survival_clock >= 8.0:
		survival_clock = fmod(survival_clock, 8.0)
		hunger = maxf(0.0,hunger - 1.15)
		thirst = maxf(0.0,thirst - 1.8)
		if moving: stamina = maxf(0.0,stamina - 2.2)
		else: stamina = minf(100.0,stamina + 1.0)
		match biome:
			"قله‌های برفی":
				warmth = maxf(0.0,warmth - (0.6 if int(inventory.get("warm_cloak",0)) > 0 else 3.2))
			"آتشفشانی":
				warmth = maxf(0.0,warmth - 2.0)
			"باتلاق":
				if int(inventory.get("antidote",0)) <= 0 and randf() < 0.12:
					health = maxf(0.0,health - 2.0)
			_:
				warmth = minf(100.0,warmth + 0.8)
		if hunger <= 0.0 or thirst <= 0.0: health = maxf(0.0,health - (4.0 if thirst <= 0.0 else 2.0))
		if warmth <= 0.0: health = maxf(0.0,health - 3.0)
		state_changed.emit()

func visit_poi(poi_name: String) -> void:
	if not expedition_active or poi_name in visited_pois: return
	visited_pois.append(poi_name)
	status_message = "مکان اسرارآمیز کشف شد: " + poi_name
	story_event.emit(status_message)
	match poi_name:
		"ویرانه داستانی":
			if current_chapter == 0: _advance_chapter()
		"غار":
			if current_chapter == 1: _advance_chapter()
		"آتشفشان":
			if current_chapter == 2: _advance_chapter()
		"مرداب":
			if current_chapter == 3 and int(inventory.get("herbs",0)) >= 3: _advance_chapter()
		"قله برفی":
			if current_chapter == 4 and int(inventory.get("warm_cloak",0)) > 0: _advance_chapter()
	state_changed.emit()

func _check_region_objective(region: String) -> void:
	if campaign_completed:
		return
	if current_chapter == 2 and region == "قلب آتش": visit_poi("آتشفشان")
	if current_chapter == 4 and region == "تاج یخ" and int(inventory.get("warm_cloak",0)) > 0: visit_poi("قله برفی")
	if current_chapter == 5 and region == "دره پادشاهی" and final_guardian_defeated: _advance_chapter()

func _advance_chapter() -> void:
	if campaign_completed:
		return
	if current_chapter >= STORY_CHAPTERS.size() - 1:
		campaign_completed = true
		status_message = "پیمان کهن کامل شد؛ سرزمین تاج‌فروافتاده آزاد شد."
	else:
		current_chapter += 1
		status_message = "فصل تازه: " + str(STORY_CHAPTERS[current_chapter].title) + "\n" + str(STORY_CHAPTERS[current_chapter].story)
	story_event.emit(status_message)
	state_changed.emit()

func record_encounter_cleared(camp_name: String, is_boss: bool) -> void:
	if camp_name not in defeated_camps:
		defeated_camps.append(camp_name)
	if camp_name == "حرم فراموش‌شده" and is_boss:
		final_guardian_defeated = true
		if current_chapter == 5 and last_region == "دره پادشاهی":
			_advance_chapter()
	status_message = "اردوگاه دشمن پاکسازی شد: " + camp_name
	story_event.emit(status_message)
	state_changed.emit()

func receive_hunt_loot(species: String) -> void:
	var loot := {"گوزن":{"hide":3,"leather":3,"food":2},"خرگوش":{"hide":1,"leather":1,"food":1},"گراز وحشی":{"hide":4,"leather":4,"food":3},"روباه":{"hide":2,"leather":2,"food":1}}
	if not loot.has(species):
		return
	for key in loot[species]:
		inventory[key] = int(inventory.get(key,0)) + int(loot[species][key])
	status_message = "غنیمت شکار به کوله گروه افزوده شد."
	state_changed.emit()

func gather(resource: String, amount: int = 1) -> Dictionary:
	if not expedition_active: return {"ok":false,"message":"برای جمع‌آوری باید گروه در سفر باشد."}
	if resource not in ["wood","stone","fiber","herbs","mushrooms","water","food","fish","iron_ore","crystal"]: return {"ok":false,"message":"این منبع در دسترس نیست."}
	if resource == "fish" and int(inventory.get("fishing_rod",0)) <= 0:
		return {"ok":false,"message":"برای ماهیگیری ابتدا چوب ماهیگیری بساز."}
	if resource in ["iron_ore","crystal"] and int(inventory.get("stone_pickaxe",0)) <= 0:
		return {"ok":false,"message":"برای استخراج معدن به کلنگ سنگی نیاز داری."}
	if not nearby_resources.has(resource):
		return {"ok":false,"message":"برای جمع‌آوری باید به یک منبع طبیعی نزدیک شوی."}
	var node_index := int(nearby_resources[resource])
	if node_index < 0 or node_index >= resource_nodes.size():
		return {"ok":false,"message":"منبع دیگر در دسترس نیست."}
	var node: Dictionary = resource_nodes[node_index]
	var collected := mini(amount,int(node.get("amount",0)))
	if collected <= 0:
		return {"ok":false,"message":"این منبع تمام شده است."}
	if _inventory_count() + collected > MAX_CARRY: return {"ok":false,"message":"ظرفیت بار گروه پر است."}
	inventory[resource] = int(inventory.get(resource,0)) + collected
	node["amount"] = int(node.get("amount",0)) - collected
	resource_nodes[node_index] = node
	var visual: Variant = node.get("visual")
	if int(node.amount) <= 0 and is_instance_valid(visual):
		visual.visible = false
	status_message = "جمع‌آوری انجام شد: %s × %d" % [resource,collected]
	if resource == "herbs" and current_chapter == 3 and int(inventory.herbs) >= 3: _advance_chapter()
	state_changed.emit()
	return {"ok":true,"message":status_message}

func craft(item_name: String) -> Dictionary:
	if item_name == "پخت ماهی" and not camp_deployed:
		return {"ok":false,"message":"برای پخت غذا ابتدا آتش اردوگاه برپا کن."}
	if not RECIPES.has(item_name): return {"ok":false,"message":"دستور ساخت ناشناخته است."}
	var recipe: Dictionary = RECIPES[item_name]
	var cost: Dictionary = recipe.cost
	for resource in cost:
		if int(inventory.get(resource,0)) < int(cost[resource]): return {"ok":false,"message":"مواد اولیه کافی نیست: " + str(resource)}
	if _inventory_count() >= MAX_CARRY: return {"ok":false,"message":"ظرفیت بار گروه پر است."}
	for resource in cost: inventory[resource] = int(inventory[resource]) - int(cost[resource])
	var output := str(recipe.output)
	inventory[output] = int(inventory.get(output,0)) + int(recipe.amount)
	status_message = item_name + " ساخته شد."
	state_changed.emit()
	return {"ok":true,"message":status_message}

func consume(item: String) -> Dictionary:
	var key := "food" if item == "غذا" else "water"
	if int(inventory.get(key,0)) <= 0: return {"ok":false,"message":"ذخیرهٔ این خوراکی تمام شده است."}
	inventory[key] = int(inventory[key]) - 1
	if key == "food": hunger = minf(100.0,hunger + 32.0)
	else: thirst = minf(100.0,thirst + 38.0)
	state_changed.emit()
	return {"ok":true,"message":"مصرف شد؛ وضعیت گروه بهتر شد."}

func deploy_camp(position: Vector3) -> Dictionary:
	if not expedition_active:
		return {"ok":false,"message":"ابتدا سفر اکتشافی را آغاز کن."}
	var has_tent := int(inventory.get("tent",0)) > 0
	var has_fire := int(inventory.get("campfire_kit",0)) > 0
	if not has_tent and not has_fire:
		return {"ok":false,"message":"برای اردوگاه به چادر یا کیت آتش نیاز داری."}
	if has_tent: inventory["tent"] = int(inventory.tent) - 1
	if has_fire: inventory["campfire_kit"] = int(inventory.campfire_kit) - 1
	camp_deployed = true
	camp_position = position
	status_message = "اردوگاه موقت برپا شد."
	state_changed.emit()
	return {"ok":true,"message":status_message,"tent":has_tent,"fire":has_fire}

func rest() -> Dictionary:
	if not expedition_active: return {"ok":false,"message":"گروه در سفر نیست."}
	if not camp_deployed: return {"ok":false,"message":"ابتدا چادر یا آتش اردوگاه را در محل امن برپا کن."}
	stamina = minf(100.0,stamina + 45.0)
	health = minf(100.0,health + 8.0)
	warmth = minf(100.0,warmth + 12.0)
	state_changed.emit()
	return {"ok":true,"message":"گروه استراحت کرد و بخشی از توانش بازیابی شد."}

func apply_combat_damage(amount: float) -> void:
	if not expedition_active:
		return
	health = maxf(0.0,health - amount * 0.18)
	if health <= 0.0:
		status_message = "گروه در نبرد از پا افتاده؛ عقب‌نشینی و درمان ضروری است."
		story_event.emit(status_message)
	state_changed.emit()

func heal() -> Dictionary:
	if int(inventory.get("bandage",0)) <= 0: return {"ok":false,"message":"بانداژ در موجودی نیست."}
	inventory.bandage = int(inventory.bandage) - 1
	health = minf(100.0,health + 28.0)
	state_changed.emit()
	return {"ok":true,"message":"زخم‌ها پانسمان شد."}

func get_status_line() -> String:
	return "سلامت %.0f | گرسنگی %.0f | تشنگی %.0f | توان %.0f | گرما %.0f" % [health,hunger,thirst,stamina,warmth]

func get_inventory_line() -> String:
	return "کوله: غذا %d | آب %d | چوب %d | سنگ %d | گیاه %d | ماهی %d | آهن %d | بلور %d" % [
		int(inventory.get("food",0)),int(inventory.get("water",0)),
		int(inventory.get("wood",0)),int(inventory.get("stone",0)),
		int(inventory.get("herbs",0)),int(inventory.get("fish",0)),
		int(inventory.get("iron_ore",0)),int(inventory.get("crystal",0))
	]

func get_chapter_line() -> String:
	if campaign_completed:
		return "داستان اصلی تکمیل شد — سوگند آخر"
	var chapter: Dictionary = STORY_CHAPTERS[current_chapter]
	return "%s — %s" % [str(chapter.title),str(chapter.objective)]

func _inventory_count() -> int:
	var total := 0
	for key in inventory: total += int(inventory[key])
	return total

func save_state() -> void:
	var data := {"health":health,"hunger":hunger,"thirst":thirst,"stamina":stamina,"warmth":warmth,"inventory":inventory,"discovered_regions":discovered_regions,"visited_pois":visited_pois,"current_chapter":current_chapter,"campaign_completed":campaign_completed,"final_guardian_defeated":final_guardian_defeated,"defeated_camps":defeated_camps}
	var file := FileAccess.open(SAVE_PATH,FileAccess.WRITE)
	if file != null: file.store_string(JSON.stringify(data))

func load_state() -> bool:
	if not FileAccess.file_exists(SAVE_PATH): return false
	var file := FileAccess.open(SAVE_PATH,FileAccess.READ)
	if file == null: return false
	var data: Variant = JSON.parse_string(file.get_as_text())
	if typeof(data) != TYPE_DICTIONARY: return false
	health = float(data.get("health",100.0))
	hunger = float(data.get("hunger",100.0))
	thirst = float(data.get("thirst",100.0))
	stamina = float(data.get("stamina",100.0))
	warmth = float(data.get("warmth",100.0))
	var saved_inventory: Variant = data.get("inventory",{})
	if typeof(saved_inventory) == TYPE_DICTIONARY:
		for key in saved_inventory: inventory[key] = int(saved_inventory[key])
	discovered_regions.clear()
	for region in data.get("discovered_regions",[]): discovered_regions.append(str(region))
	visited_pois.clear()
	for poi in data.get("visited_pois",[]): visited_pois.append(str(poi))
	current_chapter = clampi(int(data.get("current_chapter",0)),0,STORY_CHAPTERS.size()-1)
	campaign_completed = bool(data.get("campaign_completed",false))
	final_guardian_defeated = bool(data.get("final_guardian_defeated",false))
	defeated_camps.clear()
	for camp in data.get("defeated_camps",[]): defeated_camps.append(str(camp))
	return true
