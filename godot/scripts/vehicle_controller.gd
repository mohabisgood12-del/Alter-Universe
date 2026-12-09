extends CharacterBody3D

@export var acceleration := 15.0
@export var reverse_acceleration := 8.0
@export var max_forward_speed := 34.0
@export var max_reverse_speed := 10.0
@export var drag := 8.0
@export var steering_rate := 1.65

var drive_speed := 0.0

func _physics_process(delta: float) -> void:
	var throttle := Input.get_action_strength("accelerate")
	var brake := Input.get_action_strength("brake")
	var steer := Input.get_action_strength("steer_right") - Input.get_action_strength("steer_left")

	if throttle > 0.01:
		drive_speed = move_toward(drive_speed, max_forward_speed, acceleration * throttle * delta)
	elif brake > 0.01:
		if drive_speed > 0.5:
			drive_speed = move_toward(drive_speed, 0.0, acceleration * brake * delta)
		else:
			drive_speed = move_toward(drive_speed, -max_reverse_speed, reverse_acceleration * brake * delta)
	else:
		drive_speed = move_toward(drive_speed, 0.0, drag * delta)

	var steering_factor := clamp(abs(drive_speed) / 7.0, 0.0, 1.0)
	var direction_sign := sign(drive_speed) if abs(drive_speed) > 0.1 else 1.0
	rotation.y -= steer * steering_rate * steering_factor * direction_sign * delta
	var forward := -global_transform.basis.z
	velocity.x = forward.x * drive_speed
	velocity.z = forward.z * drive_speed
	velocity.y -= 9.8 * delta
	move_and_slide()
	set_meta("speed", abs(drive_speed))
