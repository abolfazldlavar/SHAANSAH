extends Node
## CC0 SFX and original/CC0 music routing for SHAANSAH.

const MANIFEST_PATH := "res://assets/audio/audio_manifest.json"
const MUSIC_PATH := "res://assets/audio/music/medieval_exploration.mp3"
const BATTLE_PATH := "res://assets/audio/music/battlefield_ambience.mp3"
var clips: Dictionary = {}
var rng := RandomNumberGenerator.new()
var music_player: AudioStreamPlayer
var sfx_players: Array[AudioStreamPlayer] = []
var sfx_cursor := 0
var current_music := "exploration"

func _ready() -> void:
	rng.randomize()
	_load_manifest()
	music_player = AudioStreamPlayer.new()
	music_player.name = "MusicPlayer"
	music_player.volume_db = -13.0
	music_player.finished.connect(_on_music_finished)
	add_child(music_player)
	for i in range(6):
		var player := AudioStreamPlayer.new()
		player.name = "SFX_%d" % i
		player.volume_db = -4.0
		add_child(player)
		sfx_players.append(player)
	play_music("exploration")

func _load_manifest() -> void:
	if not FileAccess.file_exists(MANIFEST_PATH):
		return
	var file := FileAccess.open(MANIFEST_PATH,FileAccess.READ)
	if file == null:
		return
	var parsed: Variant = JSON.parse_string(file.get_as_text())
	if typeof(parsed) != TYPE_DICTIONARY:
		return
	var categories: Variant = parsed.get("categories",{})
	if typeof(categories) == TYPE_DICTIONARY:
		for category in categories:
			var resolved: Array[String] = []
			for relative_path in categories[category]:
				resolved.append("res://assets/audio/" + str(relative_path))
			clips[str(category)] = resolved

func _load_audio(path: String) -> AudioStream:
	if path.is_empty() or not FileAccess.file_exists(path):
		return null
	return load(path) as AudioStream

func _choose(category: String) -> String:
	var choices: Array = clips.get(category,[])
	if choices.is_empty():
		return ""
	return str(choices[rng.randi_range(0,choices.size()-1)])

func play_sfx(category: String) -> void:
	var path := _choose(category)
	if path.is_empty() and category in ["victory","defeat"]:
		path = _choose("jingles")
	if path.is_empty():
		path = _choose("ui")
	if path.is_empty():
		path = _choose("combat")
	if path.is_empty():
		return
	var stream := _load_audio(path)
	if stream == null:
		return
	var player := sfx_players[sfx_cursor]
	sfx_cursor = (sfx_cursor + 1) % sfx_players.size()
	player.stream = stream
	player.play()

func play_music(category: String = "exploration") -> void:
	current_music = category
	var path := MUSIC_PATH if category == "exploration" else (BATTLE_PATH if category == "battle" else _choose("jingles"))
	if path.is_empty():
		path = MUSIC_PATH
	var stream := load(path) as AudioStream
	if stream == null and category == "battle":
		stream = _load_audio(MUSIC_PATH)
	if stream == null:
		var fallback_jingle := _choose("jingles")
		if not fallback_jingle.is_empty():
			stream = _load_audio(fallback_jingle)
	if stream == null:
		return
	music_player.stream = stream
	music_player.play()

func _on_music_finished() -> void:
	if current_music in ["exploration","battle"]:
		play_music(current_music)
