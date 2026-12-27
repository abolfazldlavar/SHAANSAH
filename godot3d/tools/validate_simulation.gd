extends SceneTree

const SettlementSimulation = preload("res://scripts/settlement_simulation.gd")
const KingdomSystems = preload("res://scripts/kingdom_systems.gd")
var failed := false

func _initialize() -> void:
	call_deferred("_run")

func _check(condition: bool, label: String) -> void:
	if not condition:
		failed = true
		push_error("SIMULATION TEST FAILED: " + label)

func _run() -> void:
	var sim = SettlementSimulation.new()
	root.add_child(sim)
	_check(int(sim.resources.wood) == 120, "starting wood")
	_check(sim.build_structure("خانه"), "house construction charges and registers")
	_check(int(sim.buildings.get("خانه", 0)) == 3, "house count increments")
	_check(not sim.build_structure("قلعه و دژ"), "unaffordable keep is rejected")
	_check(sim.build_structure("کلبه چوب‌بُر"), "lumber hut construction")
	_check(not sim.hire_worker("سنگ‌بُر"), "stonecutter requires a quarry")
	_check(sim.build_structure("معدن سنگ"), "quarry construction")
	_check(not sim.hire_worker("معدن‌کار"), "miner cannot be hired before iron mine")
	_check(sim.hire_worker("سنگ‌بُر"), "stonecutter hiring after quarry")
	_check(sim.hire_worker("چوب‌بُر"), "worker hiring")
	_check(int(sim.workers.get("چوب‌بُر", 0)) == 2, "worker roster increments")
	_check(sim.build_structure("میدان تیراندازی"), "archery range construction")
	_check(sim.recruit_unit("کماندار"), "archer recruitment from barracks")
	_check(int(sim.army.get("کماندار", 0)) == 1, "army roster increments")
	_check(sim.buy_animal("خوک"), "livestock purchase")
	_check(int(sim.animals.get("خوک", 0)) == 1, "livestock roster increments")
	_check(not sim.buy_animal("اژدها"), "unknown animal rejected")
	_check(sim.trade_wood_for_gold(), "market wood trade")
	sim.gather_wood(140)
	_check(int(sim.resources.wood) >= 45, "wood reserve before shipyard")
	_check(sim.build_structure("بندر و اسکله"), "harbor construction")
	_check(sim.build_ship(), "ship requires and consumes resources with harbor")
	sim.resources["iron"] = 20
	sim.gather_wood(80)
	_check(sim.build_special_ship("ماهیگیری"), "fishing vessel requires harbor and resources")
	_check(sim.build_special_ship("جنگی"), "warship requires harbor and resources")
	_check(int(sim.ship_types.get("ماهیگیری", 0)) == 1 and int(sim.ship_types.get("جنگی", 0)) == 1, "specialized fleet roster updates")
	_check(sim.board_passenger(), "passenger boarding")
	_check(sim.disembark_passenger(), "passenger disembarking")
	sim.set_tax_rate(99)
	_check(sim.tax_rate == 5, "tax rate clamped")
	_check(sim.set_worker_priority("چوب‌بُر",3), "worker priority assignment")
	_check(sim.worker_priority["چوب‌بُر"] == 3, "worker priority persisted in state")
	_check(not sim.set_worker_priority("فرمانده",3), "invalid worker priority rejected")
	_check(sim.set_trade_route_active(true), "maritime trade route activation")
	var gold_before_route := int(sim.resources.gold)
	var food_before_route := int(sim.resources.food)
	_check(sim.process_trade_route(), "maritime trade route dispatch")
	_check(int(sim.resources.gold) == gold_before_route + 8, "maritime trade route earns gold")
	_check(int(sim.resources.food) >= food_before_route + 2, "fishing vessel contributes provisions to trade route")
	_check(int(sim.resources.food) >= 0, "maritime trade route food cost is safe")
	sim.register_building_placement("خانه",Vector3(12.0,0.0,15.0))
	_check(sim.save_game(), "save game")
	var saved_gold := int(sim.resources.gold)
	sim.resources.gold = 0
	_check(sim.load_game(), "load game")
	_check(int(sim.resources.gold) == saved_gold, "saved resources restored")
	_check(sim.building_placements.size() == 1, "placed buildings restored")
	_check(sim.trade_route_active, "trade route state restored")
	_check(int(sim.ship_types.get("تجاری", 0)) == 1 and int(sim.ship_types.get("ماهیگیری", 0)) == 1 and int(sim.ship_types.get("جنگی", 0)) == 1, "fleet roles persist across save and load")
	_check(int(sim.worker_priority.get("چوب‌بُر",0)) == 3, "worker priority restored")
	_check(sim.storage_capacity("wood") == 250, "base warehouse capacity")
	sim.resources["wood"] = 999
	sim._clamp_resources_to_storage()
	_check(int(sim.resources.wood) == 250, "resources clamp to base storage")
	_check(sim.build_structure("انبار"), "warehouse construction")
	_check(sim.storage_capacity("wood") == 470, "warehouse increases storage")
	sim.resources["wood"] = 999
	sim._clamp_resources_to_storage()
	_check(int(sim.resources.wood) == 470, "warehouse storage limit enforced")
	sim.resources["stone"] = 100
	_check(sim.build_structure("معدن آهن"), "iron mine construction")
	_check(sim.hire_worker("معدن‌کار"), "iron miner hiring")
	sim.resources["wood"] = 100
	sim.resources["stone"] = 100
	_check(sim.build_structure("کارگاه آهنگری"), "blacksmith workshop construction")
	_check(sim.hire_worker("آهنگر"), "blacksmith hiring after workshop construction")
	sim.resources["iron"] = 10
	sim.resources["wood"] = 20
	sim._produce_resources()
	_check(int(sim.resources.iron) <= 10, "miner output is consumed by the smith production chain")
	_check(int(sim.resources.tools) > 0 or int(sim.resources.weapons) > 0, "blacksmith crafting chain")
	sim.ship_types["جنگی"] = 1
	var raid_result: Dictionary = sim.resolve_raid(1)
	_check(bool(raid_result.get("success",false)), "garrison and warship repel weak raid")
	_check(sim.raid_cooldown_days == 5, "raid cooldown starts")
	sim.queue_free()

	var needs = SettlementSimulation.new()
	root.add_child(needs)
	needs.resources["food"] = 0
	needs._advance_day()
	needs._advance_day()
	_check(needs.population == 6, "starvation warning period")
	needs._advance_day()
	_check(needs.population == 5, "population loss after prolonged starvation")
	needs.popularity = 80
	needs.resources["food"] = 100
	needs._advance_day()
	needs._advance_day()
	needs._advance_day()
	_check(needs.population == 6, "population grows after sustained prosperity")
	_check(needs.storage_capacity("food") == 180, "base food storage capacity")
	_check(needs.build_structure("انبار غذا"), "granary construction")
	_check(needs.storage_capacity("food") == 400, "granary increases food storage")
	needs.queue_free()

	var battle_win = SettlementSimulation.new()
	root.add_child(battle_win)
	var win_gold_before := int(battle_win.resources.gold)
	var win_popularity_before := int(battle_win.popularity)
	var visual_win: Dictionary = battle_win.resolve_battle_result(true, 12)
	_check(bool(visual_win.get("success", false)), "visual battle victory is authoritative")
	_check(int(battle_win.resources.gold) == win_gold_before + 12, "victory reward follows visual battle result")
	_check(battle_win.popularity == mini(100, win_popularity_before + 3), "victory popularity reward")
	_check(battle_win.raid_cooldown_days == 5, "visual battle victory starts cooldown")
	_check(not bool(battle_win.resolve_battle_result(false, 10).get("success", true)), "second raid rejected during cooldown")
	battle_win.queue_free()

	var battle_loss = SettlementSimulation.new()
	root.add_child(battle_loss)
	var loss_gold_before := int(battle_loss.resources.gold)
	var loss_food_before := int(battle_loss.resources.food)
	var loss_popularity_before := int(battle_loss.popularity)
	var visual_loss: Dictionary = battle_loss.resolve_battle_result(false, 8)
	_check(not bool(visual_loss.get("success", true)), "visual battle defeat remains a defeat")
	_check(int(battle_loss.resources.gold) == loss_gold_before - 16, "defeat gold loss follows visual battle")
	_check(int(battle_loss.resources.food) == loss_food_before - 24, "defeat food loss follows visual battle")
	_check(battle_loss.popularity == maxi(0, loss_popularity_before - 10), "defeat popularity penalty")
	_check(battle_loss.raid_losses == 1, "defeat increments raid losses")
	battle_loss.queue_free()

	var herd = SettlementSimulation.new()
	root.add_child(herd)
	herd.buildings["آغل دام"] = 1
	herd.animals["گوسفند"] = 2
	herd.resources["food"] = 80
	herd.animal_breeding_days = 6
	herd._advance_day()
	_check(int(herd.animals.get("گوسفند", 0)) + int(herd.animals.get("گاو", 0)) + int(herd.animals.get("خوک", 0)) + int(herd.animals.get("مرغ", 0)) > 3, "livestock breeding in a stocked pen")
	_check(herd.season_index >= 0 and herd.season_index <= 3, "season state is bounded")
	herd.queue_free()
	# Use a fresh simulation fixture for independent gameplay-system checks.
	var systems = KingdomSystems.new()
	var system_sim = SettlementSimulation.new()
	root.add_child(system_sim)
	systems.setup(system_sim)
	system_sim.resources["tools"] = 2
	var hunt_result: Dictionary = systems.hunt("گوزن")
	_check(bool(hunt_result.get("ok", false)), "hunting consumes provisions and grants meat and hide")
	_check(int(system_sim.resources.get("leather", 0)) == 3, "hunting grants leather")
	system_sim.buildings["کارگاه آهنگری"] = 1
	system_sim.resources["iron"] = 6
	system_sim.resources["wood"] = 4
	_check(bool(systems.craft_equipment("سلاح").get("ok", false)), "blacksmith crafts weapons")
	_check(int(system_sim.resources.get("weapons", 0)) == 1, "crafted weapon enters inventory")
	system_sim.resources["gold"] = 30
	_check(bool(systems.negotiate("اتحاد شمال", "هدیه").get("ok", false)), "diplomatic gift improves faction relation")
	_check(int(systems.relations["اتحاد شمال"]) == 12, "diplomatic relation persists in runtime")
	system_sim.buildings["بندر و اسکله"] = 1
	system_sim.ships = 1
	system_sim.resources["gold"] = 30
	system_sim.resources["food"] = 30
	_check(bool(systems.explore("جزیره زمرد").get("ok", false)), "ship expedition discovers a region")
	_check(systems.discovered_regions.has("جزیره زمرد"), "discovered island is added to map state")
	_check(bool(systems.claim_quest("کاوشگر").get("ok", false)), "explorer quest can be claimed after discovery")
	_check(bool(systems.negotiate("امارت ساحلی", "تجارت").get("ok", false)), "first trade advances merchant quest")
	_check(bool(systems.negotiate("امارت ساحلی", "تجارت").get("ok", false)), "second trade advances merchant quest")
	_check(bool(systems.negotiate("امارت ساحلی", "تجارت").get("ok", false)), "third trade advances merchant quest")
	_check(int(systems.quest_progress.get("بازرگان جوان", 0)) == 3, "merchant quest reaches target")
	_check(bool(systems.claim_quest("بازرگان جوان").get("ok", false)), "merchant quest reward can be claimed")
	system_sim.queue_free()
	systems.queue_free()
	if failed:
		push_error("Settlement simulation validation failed.")
		quit(1)
	else:
		print("Settlement simulation validation passed.")
		quit(0)
