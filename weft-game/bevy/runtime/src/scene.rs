//! The Bevy app both hosts run: a rotating cube driven by Kotlin messages, reporting FPS back.
//!
//! Only three things differ between an Android `SurfaceView` and an iOS `MTKView`: the raw-window
//! handle, the wgpu backend that handle implies (Vulkan or Metal), and where packaged assets are
//! read from. Everything else — the window entity, the scene, the command queue, the frame pacing —
//! is the same code.

use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex};
use std::time::Duration;

use bevy::app::{App, AppExit, ScheduleRunnerPlugin};
use bevy::asset::AssetApp;
use bevy::asset::io::{AssetSourceBuilder, AssetSourceId};
use bevy::ecs::message::MessageWriter;
use bevy::prelude::*;
use bevy::render::RenderPlugin;
use bevy::render::pipelined_rendering::PipelinedRenderingPlugin;
use bevy::render::settings::{Backends, RenderCreation, WgpuSettings};
use bevy::window::{PresentMode, PrimaryWindow, RawHandleWrapper, WindowPlugin, WindowResolution, WindowWrapper};

use crate::bridge;

#[cfg(target_os = "android")]
use crate::app_view::AndroidSurface as PlatformSurface;
#[cfg(target_os = "android")]
use crate::asset_io::AndroidAssetReader;
#[cfg(target_os = "ios")]
use crate::app_view_ios::IosSurface as PlatformSurface;
#[cfg(target_os = "ios")]
use crate::asset_io_ios::BundleAssetReader;

/// Flags the Kotlin side can flip from any thread.
#[derive(Resource, Clone)]
pub struct RuntimeControl {
    pub paused: Arc<AtomicBool>,
    pub stop: Arc<AtomicBool>,
    pub pending_size: Arc<Mutex<Option<(u32, u32)>>>,
}

impl RuntimeControl {
    pub fn new() -> Self {
        Self {
            paused: Arc::new(AtomicBool::new(false)),
            stop: Arc::new(AtomicBool::new(false)),
            pending_size: Arc::new(Mutex::new(None)),
        }
    }

    pub fn pause(&self, paused: bool) {
        self.paused.store(paused, Ordering::SeqCst);
    }

    pub fn request_stop(&self) {
        self.stop.store(true, Ordering::SeqCst);
    }

    pub fn resize(&self, width: u32, height: u32) {
        if let Ok(mut slot) = self.pending_size.lock() {
            *slot = Some((width, height));
        }
    }
}

impl Default for RuntimeControl {
    fn default() -> Self {
        Self::new()
    }
}

#[derive(Resource)]
struct SceneState {
    speed: f32,
    color: Color,
    frame: u64,
}

#[derive(Component)]
struct Cube;

#[derive(Debug, Clone, Copy)]
pub struct SceneConfig {
    pub speed: f32,
    pub color: Color,
}

impl Default for SceneConfig {
    fn default() -> Self {
        Self { speed: 1.0, color: Color::srgb(1.0, 0.45, 0.18) }
    }
}

pub fn parse_config(json: &str) -> SceneConfig {
    let mut config = SceneConfig::default();
    let Ok(value) = serde_json::from_str::<serde_json::Value>(json) else { return config };
    if let Some(speed) = value.get("speed").and_then(|value| value.as_f64()) {
        config.speed = (speed as f32).clamp(0.0, 20.0);
    }
    if let Some(color) = value.get("color").and_then(|value| value.as_str()).and_then(parse_color) {
        config.color = color;
    }
    config
}

/// `#rrggbb` or `r,g,b` in 0..1.
pub fn parse_color(text: &str) -> Option<Color> {
    let text = text.trim();
    if let Some(hex) = text.strip_prefix('#') {
        if hex.len() == 6 {
            let red = u8::from_str_radix(&hex[0..2], 16).ok()?;
            let green = u8::from_str_radix(&hex[2..4], 16).ok()?;
            let blue = u8::from_str_radix(&hex[4..6], 16).ok()?;
            return Some(Color::srgb(red as f32 / 255.0, green as f32 / 255.0, blue as f32 / 255.0));
        }
        return None;
    }
    let channels: Vec<f32> = text.split(',').filter_map(|channel| channel.trim().parse().ok()).collect();
    if channels.len() == 3 {
        return Some(Color::srgb(channels[0], channels[1], channels[2]));
    }
    None
}

/// Builds the whole Bevy app for one surface.
///
/// The window entity is created here rather than by `WindowPlugin` because there is no desktop
/// window system to create one from: the handle comes from Kotlin.
pub fn build_app(
    surface: PlatformSurface,
    width: u32,
    height: u32,
    density: f32,
    config: SceneConfig,
    control: RuntimeControl,
) -> App {
    let mut app = App::new();

    // Must be registered before `DefaultPlugins`, because `AssetPlugin` builds its sources once.
    app.register_asset_source(AssetSourceId::Default, AssetSourceBuilder::new(platform_asset_reader));

    app.add_plugins(
        DefaultPlugins
            .build()
            // Rendering on the same thread as the schedule: fewer moving parts while we prove the
            // window/surface path, and it keeps every JNI callback on our own thread.
            .disable::<PipelinedRenderingPlugin>()
            .set(WindowPlugin { primary_window: None, ..default() })
            .set(RenderPlugin {
                render_creation: RenderCreation::from(WgpuSettings { backends: Some(backend()), ..default() }),
                ..default()
            }),
    );

    // Pacing comes from the FIFO swap chain; the wait is only a ceiling for a surface that is not
    // presenting (for example while the app is hidden).
    app.add_plugins(ScheduleRunnerPlugin::run_loop(Duration::from_secs_f64(1.0 / 120.0)));

    let window = Window {
        resolution: WindowResolution::new(width.max(1), height.max(1)).with_scale_factor_override(density.max(0.1)),
        present_mode: PresentMode::Fifo,
        resizable: false,
        ..default()
    };
    let raw_handle = RawHandleWrapper::new(&WindowWrapper::new(surface))
        .expect("the platform surface implements HasWindowHandle/HasDisplayHandle");
    app.world_mut().spawn((window, PrimaryWindow, raw_handle));

    app.insert_resource(ClearColor(Color::srgb(0.02, 0.024, 0.04)));
    app.insert_resource(GlobalAmbientLight { color: Color::WHITE, brightness: 220.0, ..default() });
    app.insert_resource(SceneState { speed: config.speed, color: config.color, frame: 0 });
    app.insert_resource(control);

    app.add_systems(Startup, setup_scene);
    app.add_systems(PreUpdate, (frame_gate, exit_on_stop).chain());
    app.add_systems(Update, (apply_scene_commands, apply_pending_size, spin_cube));
    app.add_systems(Last, (report_frame_stats, report_ready));

    app
}

/// The one wgpu backend the host's native window supports: Vulkan on Android, Metal on iOS.
fn backend() -> Backends {
    #[cfg(target_os = "android")]
    {
        Backends::VULKAN
    }
    #[cfg(target_os = "ios")]
    {
        Backends::METAL
    }
}

/// Reader for the assets the app shipped, resolved per host (an `AAssetManager` or the app bundle).
fn platform_asset_reader() -> Box<dyn bevy::asset::io::ErasedAssetReader> {
    #[cfg(target_os = "android")]
    {
        Box::new(AndroidAssetReader)
    }
    #[cfg(target_os = "ios")]
    {
        Box::new(BundleAssetReader)
    }
}

fn setup_scene(
    mut commands: Commands,
    mut meshes: ResMut<Assets<Mesh>>,
    mut materials: ResMut<Assets<StandardMaterial>>,
    state: Res<SceneState>,
) {
    commands.spawn((
        Mesh3d(meshes.add(Cuboid::new(1.0, 1.0, 1.0))),
        MeshMaterial3d(materials.add(StandardMaterial {
            base_color: state.color,
            metallic: 0.25,
            perceptual_roughness: 0.35,
            ..default()
        })),
        Transform::default(),
        Cube,
    ));

    commands.spawn((
        Mesh3d(meshes.add(Cuboid::new(12.0, 0.04, 12.0))),
        MeshMaterial3d(materials.add(StandardMaterial {
            base_color: Color::srgb(0.11, 0.12, 0.16),
            perceptual_roughness: 0.9,
            ..default()
        })),
        Transform::from_xyz(0.0, -0.62, 0.0),
    ));

    commands.spawn((
        Camera3d::default(),
        Transform::from_xyz(0.0, 1.7, 3.6).looking_at(Vec3::new(0.0, 0.0, 0.0), Vec3::Y),
    ));

    commands.spawn((
        DirectionalLight { illuminance: 10_000.0, shadow_maps_enabled: true, ..default() },
        Transform::from_rotation(Quat::from_euler(EulerRot::XYZ, -0.75, 0.6, 0.0)),
    ));
}

/// Blocks the frame while Kotlin has asked us to pause, and wakes up on resume or stop.
fn frame_gate(control: Res<RuntimeControl>) {
    while control.paused.load(Ordering::SeqCst) && !control.stop.load(Ordering::SeqCst) {
        std::thread::sleep(Duration::from_millis(5));
    }
}

fn exit_on_stop(mut exit: MessageWriter<AppExit>, control: Res<RuntimeControl>) {
    if control.stop.load(Ordering::SeqCst) {
        exit.write(AppExit::Success);
    }
}

fn apply_scene_commands(
    mut state: ResMut<SceneState>,
    mut materials: ResMut<Assets<StandardMaterial>>,
    cube: Query<&MeshMaterial3d<StandardMaterial>, With<Cube>>,
) {
    for command in bridge::drain_commands() {
        match (command.target.as_str(), command.method.as_str()) {
            ("scene", "setSpeed") => match command.payload.trim().parse::<f32>() {
                Ok(speed) => {
                    state.speed = speed.clamp(0.0, 20.0);
                    bridge::message("scene", "speed", &format!("{:.2}", state.speed));
                }
                Err(_) => bridge::message("scene", "error", "setSpeed expects a number"),
            },
            ("scene", "setColor") => match parse_color(&command.payload) {
                Some(color) => {
                    state.color = color;
                    for material in &cube {
                        if let Some(mut material) = materials.get_mut(&material.0) {
                            material.base_color = color;
                        }
                    }
                    bridge::message("scene", "color", &command.payload);
                }
                None => bridge::message("scene", "error", "setColor expects #rrggbb or r,g,b"),
            },
            ("scene", "ping") => bridge::message("scene", "pong", &command.payload),
            _ => bridge::message("scene", "unknown", &format!("{}/{}", command.target, command.method)),
        }
    }
}

fn apply_pending_size(control: Res<RuntimeControl>, mut windows: Query<&mut Window, With<PrimaryWindow>>) {
    let pending = control.pending_size.lock().ok().and_then(|mut slot| slot.take());
    let Some((width, height)) = pending else { return };
    if let Ok(mut window) = windows.single_mut() {
        window.resolution.set_physical_resolution(width.max(1), height.max(1));
    }
}

fn spin_cube(time: Res<Time>, state: Res<SceneState>, mut cube: Query<&mut Transform, With<Cube>>) {
    let delta = time.delta_secs();
    for mut transform in &mut cube {
        transform.rotate_y(state.speed * delta);
        transform.rotate_x(state.speed * 0.35 * delta);
    }
}

fn report_frame_stats(
    time: Res<Time>,
    mut state: ResMut<SceneState>,
    mut elapsed: Local<f32>,
    mut frames: Local<u32>,
) {
    *elapsed += time.delta_secs();
    *frames += 1;
    state.frame += 1;
    if *elapsed >= 0.5 {
        bridge::frame(*frames as f32 / *elapsed, state.frame as i64);
        *elapsed = 0.0;
        *frames = 0;
    }
}

fn report_ready(mut seen: Local<u32>) {
    *seen += 1;
    if *seen == 2 {
        bridge::ready();
    }
}
