extends Node3D

const CITY_SPACING := 62.0
const CITY_RADIUS := 5
const TARGET_FPS := 40
const MODEL_ROOT := "res://assets/models/"
const MODEL_PATHS := [
	"residencial/casa_simples.glb", "residencial/casa_sobrado.glb",
	"residencial/casas_geminadas.glb", "residencial/predio_apartamentos.glb",
	"residencial/predio_alto.glb", "comercial/loja_esquina.glb",
	"comercial/mercado.glb", "comercial/restaurante.glb", "comercial/hotel.glb",
	"comercial/shopping.glb", "publicos/hospital.glb", "publicos/policia.glb",
	"publicos/prefeitura.glb", "publicos/universidade.glb",
	"industrial/oficina.glb", "industrial/galpao.glb", "industrial/porto.glb",
	"vegetacao/ipe_amarelo.glb", "veiculos/carro.glb", "veiculos/taxi.glb"
]

var player: CharacterBody3D
var camera: Camera3D
var camera_arm: SpringArm3D
var touch_look_active := false
var last_look_position := Vector2.ZERO
var speed_label: Label
var fps_label: Label
var status_label: Label
var traffic: Array[Node3D] = []
var model_cache: Dictionary = {}
var pedestrians: Array[Node3D] = []
var fps_sample_time := 0.0
var fps_samples := 0
var low_fps_time := 0.0
var high_fps_time := 0.0
var adaptive_scale := 0.8
var hosted_world_id := "prime_alpha"
var hosted_player_name := "Architect"
var hosted_active_card_ids: PackedStringArray = []

func _ready() -> void:
	_configure_input()
	_read_host_context()
	Engine.max_fps = TARGET_FPS
	_build_environment()
	await _preload_models()
	await _build_city()
	_build_player()
	_build_traffic()
	_build_pedestrians()
	_build_hud()
	_update_quality_label()

func _read_host_context() -> void:
	var bridge = Engine.get_singleton("AlterBridge")
	if bridge == null:
		return
	hosted_world_id = str(bridge.getWorldId())
	hosted_player_name = str(bridge.getPlayerName())
	var card_ids := str(bridge.getActiveCardIds())
	if not card_ids.is_empty():
		hosted_active_card_ids = card_ids.split(",", false)

func _configure_input() -> void:
	_bind_key("accelerate", KEY_W)
	_bind_key("accelerate", KEY_UP)
	_bind_key("brake", KEY_S)
	_bind_key("brake", KEY_DOWN)
	_bind_key("steer_left", KEY_A)
	_bind_key("steer_left", KEY_LEFT)
	_bind_key("steer_right", KEY_D)
	_bind_key("steer_right", KEY_RIGHT)

func _bind_key(action: String, keycode: Key) -> void:
	if not InputMap.has_action(action):
		InputMap.add_action(action)
	var event := InputEventKey.new()
	event.keycode = keycode
	InputMap.action_add_event(action, event)

func _preload_models() -> void:
	# Start all GLB reads on worker threads so Android's main thread stays responsive.
	for relative_path in MODEL_PATHS:
		var full_path: String = str(MODEL_ROOT) + str(relative_path)
		if ResourceLoader.exists(full_path):
			ResourceLoader.load_threaded_request(full_path)
	for relative_path in MODEL_PATHS:
		var full_path: String = str(MODEL_ROOT) + str(relative_path)
		if not ResourceLoader.exists(full_path):
			continue
		var status := ResourceLoader.load_threaded_get_status(full_path)
		while status == ResourceLoader.THREAD_LOAD_IN_PROGRESS:
			await get_tree().process_frame
			status = ResourceLoader.load_threaded_get_status(full_path)
		if status == ResourceLoader.THREAD_LOAD_LOADED:
			model_cache[relative_path] = ResourceLoader.load_threaded_get(full_path)

func _process(delta: float) -> void:
	_update_traffic(delta)
	_update_pedestrians(delta)
	_update_fps_budget(delta)

func _physics_process(_delta: float) -> void:
	if player == null or speed_label == null:
		return
	var kmh := int(player.get_meta("speed", 0.0) * 3.6)
	speed_label.text = "%03d KM/H" % kmh
	status_label.text = "%s • %s • %d ACTIVE LAWS • %s" % [hosted_world_id, hosted_player_name, hosted_active_card_ids.size(), ("CRUISING" if kmh > 2 else "PARKED")]

func _build_environment() -> void:
	var world_env := WorldEnvironment.new()
	var environment := Environment.new()
	environment.background_mode = Environment.BG_SKY
	var sky := Sky.new()
	var sky_mat := ProceduralSkyMaterial.new()
	sky_mat.sky_top_color = Color(0.12, 0.28, 0.46)
	sky_mat.sky_horizon_color = Color(0.64, 0.73, 0.78)
	sky_mat.ground_bottom_color = Color(0.12, 0.14, 0.16)
	sky_mat.ground_horizon_color = Color(0.48, 0.53, 0.54)
	sky.sky_material = sky_mat
	environment.sky = sky
	environment.ambient_light_source = Environment.AMBIENT_SOURCE_SKY
	environment.ambient_light_energy = 0.65
	environment.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	environment.fog_enabled = true
	environment.fog_light_color = Color(0.58, 0.66, 0.7)
	environment.fog_density = 0.0012
	environment.ssr_enabled = false
	environment.ssao_enabled = false
	environment.glow_enabled = false
	world_env.environment = environment
	add_child(world_env)

	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-48, -32, 0)
	sun.light_energy = 1.15
	sun.shadow_enabled = true
	sun.directional_shadow_max_distance = 90.0
	sun.directional_shadow_mode = DirectionalLight3D.SHADOW_ORTHOGONAL
	add_child(sun)

func _build_city() -> void:
	var placement_count := 0
	_add_box("Ground", Vector3(0, -0.7, 0), Vector3(760, 1, 760), Color(0.18, 0.28, 0.2), true)
	# Long static road ribbons avoid per-frame mesh generation.
	for i in range(-CITY_RADIUS, CITY_RADIUS + 1):
		var p := float(i) * CITY_SPACING
		_add_box("Road_X_%d" % i, Vector3(0, -0.12, p), Vector3(760, 0.22, 13.5), Color(0.105, 0.12, 0.135), false)
		_add_box("Road_Z_%d" % i, Vector3(p, -0.11, 0), Vector3(13.5, 0.23, 760), Color(0.105, 0.12, 0.135), false)
		_add_box("Walk_X_%d" % i, Vector3(0, 0.02, p + 8.3), Vector3(760, 0.25, 2.8), Color(0.48, 0.49, 0.46), false)
		_add_box("Walk_Z_%d" % i, Vector3(p + 8.3, 0.02, 0), Vector3(2.8, 0.25, 760), Color(0.48, 0.49, 0.46), false)

	var building_paths := [
		"residencial/casa_simples.glb",
		"residencial/casa_sobrado.glb",
		"residencial/casas_geminadas.glb",
		"residencial/predio_apartamentos.glb",
		"residencial/predio_alto.glb",
		"comercial/loja_esquina.glb",
		"comercial/mercado.glb",
		"comercial/restaurante.glb",
		"comercial/hotel.glb",
		"publicos/hospital.glb",
		"publicos/policia.glb",
		"publicos/prefeitura.glb",
		"publicos/universidade.glb",
		"industrial/oficina.glb",
		"industrial/galpao.glb"
	]
	var rng := RandomNumberGenerator.new()
	rng.seed = 241209
	for x in range(-CITY_RADIUS, CITY_RADIUS):
		for z in range(-CITY_RADIUS, CITY_RADIUS):
			if abs(x) < 1 and abs(z) < 1:
				continue
			var path: String = building_paths[rng.randi_range(0, building_paths.size() - 1)]
			var asset := _load_model(path)
			if asset == null:
				continue
			var building := asset.instantiate() as Node3D
			if building == null:
				continue
			building.position = Vector3(x * CITY_SPACING + rng.randf_range(-8, 8), 0, z * CITY_SPACING + rng.randf_range(-8, 8))
			building.rotation.y = rng.randf_range(0.0, TAU)
			building.scale = Vector3.ONE * rng.randf_range(4.0, 6.5)
			add_child(building)
			placement_count += 1
			if placement_count % 6 == 0:
				await get_tree().process_frame

	_spawn_landmark("publicos/prefeitura.glb", Vector3(0, 0, -CITY_SPACING * 2.0), 7.0)
	_spawn_landmark("publicos/hospital.glb", Vector3(CITY_SPACING * 2.0, 0, 0), 6.0)
	_spawn_landmark("industrial/porto.glb", Vector3(-CITY_SPACING * 3.0, 0, CITY_SPACING * 3.0), 6.0)
	_spawn_landmark("comercial/shopping.glb", Vector3(CITY_SPACING * 3.0, 0, CITY_SPACING * 2.0), 6.0)

	for i in range(48):
		var tree := _load_model("vegetacao/ipe_amarelo.glb")
		if tree == null:
			break
		var instance := tree.instantiate() as Node3D
		if instance == null:
			continue
		instance.position = Vector3(randf_range(-330, 330), 0, randf_range(-330, 330))
		instance.scale = Vector3.ONE * randf_range(2.0, 3.2)
		add_child(instance)
		placement_count += 1
		if placement_count % 6 == 0:
			await get_tree().process_frame

func _spawn_landmark(path: String, at: Vector3, size: float) -> void:
	var packed := _load_model(path)
	if packed == null:
		return
	var node := packed.instantiate() as Node3D
	if node == null:
		return
	node.position = at
	node.scale = Vector3.ONE * size
	add_child(node)

func _build_player() -> void:
	player = CharacterBody3D.new()
	player.name = "PlayerVehicle"
	player.set_script(load("res://scripts/vehicle_controller.gd"))
	player.position = Vector3(0, 0.25, 18)
	player.set_meta("speed", 0.0)
	add_child(player)

	var collision := CollisionShape3D.new()
	var shape := BoxShape3D.new()
	shape.size = Vector3(2.0, 1.2, 4.2)
	collision.shape = shape
	collision.position.y = 0.55
	player.add_child(collision)

	var car_scene := _load_model("veiculos/carro.glb")
	if car_scene != null:
		var car := car_scene.instantiate() as Node3D
		if car != null:
			car.scale = Vector3.ONE * 1.65
			car.position.y = 0.15
			player.add_child(car)
	else:
		var fallback := MeshInstance3D.new()
		var mesh := BoxMesh.new()
		mesh.size = Vector3(1.8, 0.8, 3.6)
		fallback.mesh = mesh
		player.add_child(fallback)

	var spring := SpringArm3D.new()
	spring.spring_length = 8.0
	spring.position = Vector3(0, 3.1, 0)
	spring.rotation_degrees.x = -12
	spring.margin = 0.2
	player.add_child(spring)
	camera_arm = spring
	camera = Camera3D.new()
	camera.current = true
	camera.fov = 72
	spring.add_child(camera)

func _build_traffic() -> void:
	var rng := RandomNumberGenerator.new()
	rng.seed = 88021
	for i in range(10):
		var packed := _load_model("veiculos/taxi.glb" if i % 3 == 0 else "veiculos/carro.glb")
		if packed == null:
			continue
		var car := packed.instantiate() as Node3D
		if car == null:
			continue
		car.scale = Vector3.ONE * 1.35
		var lane := rng.randi_range(-CITY_RADIUS, CITY_RADIUS) * CITY_SPACING
		car.position = Vector3(rng.randf_range(-330, 330), 0.15, lane + rng.randf_range(-3, 3))
		car.set_meta("cruise_speed", rng.randf_range(7.0, 13.0))
		car.set_meta("direction", 1.0 if i % 2 == 0 else -1.0)
		add_child(car)
		traffic.append(car)

func _build_pedestrians() -> void:
	for i in range(22):
		var person := MeshInstance3D.new()
		var capsule := CapsuleMesh.new()
		capsule.radius = 0.32
		capsule.height = 1.65
		person.mesh = capsule
		var material := StandardMaterial3D.new()
		material.albedo_color = Color.from_hsv(randf(), 0.42, 0.8)
		person.material_override = material
		person.position = Vector3(randf_range(-290, 290), 0.85, randf_range(-290, 290))
		person.set_meta("walk_phase", randf() * TAU)
		person.set_meta("home", person.position)
		add_child(person)
		pedestrians.append(person)

func _build_hud() -> void:
	var layer := CanvasLayer.new()
	layer.layer = 5
	add_child(layer)
	var root := Control.new()
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	layer.add_child(root)

	var top := HBoxContainer.new()
	top.position = Vector2(24, 18)
	top.add_theme_constant_override("separation", 14)
	root.add_child(top)
	speed_label = Label.new()
	speed_label.text = "000 KM/H"
	speed_label.add_theme_font_size_override("font_size", 28)
	top.add_child(speed_label)
	fps_label = Label.new()
	fps_label.text = "FPS --"
	fps_label.add_theme_font_size_override("font_size", 16)
	top.add_child(fps_label)
	status_label = Label.new()
	status_label.text = "ALTER UNIVERSE  •  FREE ROAM"
	status_label.add_theme_font_size_override("font_size", 16)
	top.add_child(status_label)

	# A transparent input surface lets the player rotate the chase camera with a thumb swipe.
	var look_surface := Control.new()
	look_surface.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	look_surface.mouse_filter = Control.MOUSE_FILTER_STOP
	look_surface.gui_input.connect(_on_look_surface_input)
	root.add_child(look_surface)

	# Controls are anchored to the lower corners so they remain reachable on different phones.
	_add_mobile_button(root, "◀", "steer_left", 0.025, 0.69, 0.105, 0.91)
	_add_mobile_button(root, "▶", "steer_right", 0.115, 0.69, 0.195, 0.91)
	_add_mobile_button(root, "BRAKE", "brake", 0.765, 0.72, 0.875, 0.92)
	_add_mobile_button(root, "DRIVE", "accelerate", 0.885, 0.65, 0.985, 0.92)

	var hint := Label.new()
	hint.text = "SWIPE RIGHT SIDE TO LOOK AROUND"
	hint.add_theme_font_size_override("font_size", 12)
	hint.modulate = Color(1, 1, 1, 0.72)
	hint.anchor_left = 0.5
	hint.anchor_right = 0.5
	hint.anchor_top = 1.0
	hint.anchor_bottom = 1.0
	hint.offset_left = -125
	hint.offset_right = 125
	hint.offset_top = -34
	hint.offset_bottom = -12
	hint.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	root.add_child(hint)

func _add_mobile_button(root: Control, title: String, action: String, left: float, top: float, right: float, bottom: float) -> void:
	var button := Button.new()
	button.text = title
	button.anchor_left = left
	button.anchor_top = top
	button.anchor_right = right
	button.anchor_bottom = bottom
	button.offset_left = 0
	button.offset_top = 0
	button.offset_right = 0
	button.offset_bottom = 0
	button.custom_minimum_size = Vector2(72, 72)
	button.add_theme_font_size_override("font_size", 18)
	button.focus_mode = Control.FOCUS_NONE
	button.modulate = Color(1, 1, 1, 0.88)
	button.button_down.connect(func(): Input.action_press(action))
	button.button_up.connect(func(): Input.action_release(action))
	root.add_child(button)

func _on_look_surface_input(event: InputEvent) -> void:
	if event is InputEventScreenTouch:
		if event.pressed:
			touch_look_active = event.position.x > get_viewport().get_visible_rect().size.x * 0.38
			last_look_position = event.position
		else:
			touch_look_active = false
	elif event is InputEventScreenDrag and touch_look_active:
		_rotate_camera_from_drag(event.relative)
	elif event is InputEventMouseButton and event.button_index == MOUSE_BUTTON_LEFT:
		touch_look_active = event.pressed and event.position.x > get_viewport().get_visible_rect().size.x * 0.38
		last_look_position = event.position
	elif event is InputEventMouseMotion and touch_look_active and Input.is_mouse_button_pressed(MOUSE_BUTTON_LEFT):
		_rotate_camera_from_drag(event.relative)

func _rotate_camera_from_drag(relative: Vector2) -> void:
	if camera_arm == null:
		return
	camera_arm.rotation.y -= relative.x * 0.006
	camera_arm.rotation.x = clamp(camera_arm.rotation.x - relative.y * 0.004, deg_to_rad(-28.0), deg_to_rad(8.0))

func _update_traffic(delta: float) -> void:
	for car in traffic:
		var direction: float = car.get_meta("direction", 1.0)
		var cruise: float = car.get_meta("cruise_speed", 9.0)
		car.position.x += direction * cruise * delta
		if car.position.x > 370:
			car.position.x = -370
		elif car.position.x < -370:
			car.position.x = 370
		car.rotation.y = PI / 2.0 if direction > 0 else -PI / 2.0

func _update_pedestrians(delta: float) -> void:
	for person in pedestrians:
		var phase: float = person.get_meta("walk_phase", 0.0) + delta * 0.7
		person.set_meta("walk_phase", phase)
		var home: Vector3 = person.get_meta("home")
		person.position.x = home.x + sin(phase) * 2.0
		person.position.z = home.z + cos(phase * 0.7) * 1.5

func _update_fps_budget(delta: float) -> void:
	fps_sample_time += delta
	fps_samples += 1
	if fps_sample_time < 1.0:
		return
	var measured := float(fps_samples) / fps_sample_time
	fps_label.text = "FPS %02d / %02d" % [roundi(measured), TARGET_FPS]
	if measured < 37.0:
		low_fps_time += fps_sample_time
		high_fps_time = 0.0
	elif measured > 42.0:
		high_fps_time += fps_sample_time
		low_fps_time = 0.0
	else:
		low_fps_time = 0.0
		high_fps_time = 0.0

	if low_fps_time >= 2.0 and adaptive_scale > 0.62:
		adaptive_scale = max(0.62, adaptive_scale - 0.08)
		get_viewport().scaling_3d_scale = adaptive_scale
		low_fps_time = 0.0
		_update_quality_label()
	elif high_fps_time >= 5.0 and adaptive_scale < 0.8:
		adaptive_scale = min(0.8, adaptive_scale + 0.04)
		get_viewport().scaling_3d_scale = adaptive_scale
		high_fps_time = 0.0
		_update_quality_label()
	fps_sample_time = 0.0
	fps_samples = 0

func _update_quality_label() -> void:
	if status_label != null:
		status_label.text = "CITY FREE ROAM  •  RENDER %.0f%%" % (adaptive_scale * 100.0)

func _add_box(label: String, at: Vector3, dimensions: Vector3, color: Color, collision: bool) -> void:
	var root: Node3D
	if collision:
		root = StaticBody3D.new()
	else:
		root = Node3D.new()
	root.name = label
	root.position = at
	var mesh_instance := MeshInstance3D.new()
	var mesh := BoxMesh.new()
	mesh.size = dimensions
	mesh_instance.mesh = mesh
	var material := StandardMaterial3D.new()
	material.albedo_color = color
	material.roughness = 0.94
	mesh_instance.material_override = material
	root.add_child(mesh_instance)
	if collision:
		var collider := CollisionShape3D.new()
		var box := BoxShape3D.new()
		box.size = dimensions
		collider.shape = box
		root.add_child(collider)
	add_child(root)

func _load_model(relative_path: String) -> PackedScene:
	return model_cache.get(relative_path) as PackedScene
