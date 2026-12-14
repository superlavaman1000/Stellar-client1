// Stellar Launcher native side (preview).
//
// Implements the command contract in docs/LAUNCHER_BACKEND.md. What works for real in this preview:
// instances are created and listed from the launcher's own data folder (never `.minecraft`).
// Microsoft sign-in and launching the game are not built yet; those commands return a clear error
// instead of pretending to succeed.

#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

use serde::{Deserialize, Serialize};
use serde_json::Value;
use std::fs;
use std::path::{Path, PathBuf};
use std::time::{SystemTime, UNIX_EPOCH};
use tauri::{AppHandle, Manager};

const MANIFEST_FILE: &str = "stellar-instance.json";
const MINECRAFT_VERSION: &str = "1.21.1";
const FABRIC_LOADER_VERSION: &str = "0.20.1";
const PRESETS: [&str; 5] = ["pvp", "builder", "survival", "low-end", "custom"];

const SIGN_IN_UNAVAILABLE: &str = "Microsoft sign-in isn't available in this preview yet. \
It needs an Azure app registration approved by Mojang.";
const LAUNCH_UNAVAILABLE: &str = "Launching the game isn't available in this preview yet.";

#[derive(Serialize)]
struct Account {
    name: String,
    uuid: String,
}

#[derive(Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct Loader {
    #[serde(rename = "type")]
    kind: String,
    version: String,
}

/// Mirrors shared/schemas/instance-manifest.schema.json (schemaVersion 1).
#[derive(Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct InstanceManifest {
    schema_version: u32,
    id: String,
    name: String,
    preset: String,
    minecraft: String,
    loader: Loader,
    mods: Vec<Value>,
    #[serde(skip_serializing_if = "Option::is_none")]
    created_at: Option<String>,
    #[serde(default)]
    last_played_at: Option<String>,
}

fn instances_dir(app: &AppHandle) -> Result<PathBuf, String> {
    let base = app
        .path()
        .app_data_dir()
        .map_err(|e| format!("Couldn't find the launcher data folder: {e}"))?;
    Ok(base.join("instances"))
}

fn read_manifest(path: &Path) -> Option<InstanceManifest> {
    let text = fs::read_to_string(path).ok()?;
    let m: InstanceManifest = serde_json::from_str(&text).ok()?;
    (m.schema_version == 1).then_some(m)
}

/// Lowercase ASCII slug used as the first part of an instance folder name.
fn slug(name: &str) -> String {
    let mut out = String::new();
    for c in name.chars() {
        if c.is_ascii_alphanumeric() {
            out.push(c.to_ascii_lowercase());
        } else if !out.ends_with('-') && !out.is_empty() {
            out.push('-');
        }
    }
    let out = out.trim_end_matches('-').to_string();
    if out.is_empty() { "instance".into() } else { out.chars().take(32).collect() }
}

/// UTC ISO-8601 timestamp without external crates (civil-from-days algorithm).
fn iso_now(ms: u128) -> String {
    let secs = (ms / 1000) as i64;
    let (days, rem) = (secs.div_euclid(86_400), secs.rem_euclid(86_400));
    let z = days + 719_468;
    let era = z.div_euclid(146_097);
    let doe = z - era * 146_097;
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = doy - (153 * mp + 2) / 5 + 1;
    let m = if mp < 10 { mp + 3 } else { mp - 9 };
    let y = yoe + era * 400 + if m <= 2 { 1 } else { 0 };
    format!(
        "{y:04}-{m:02}-{d:02}T{:02}:{:02}:{:02}Z",
        rem / 3600,
        (rem % 3600) / 60,
        rem % 60
    )
}

#[tauri::command]
fn get_account() -> Option<Account> {
    None
}

#[tauri::command]
fn sign_in() -> Result<Account, String> {
    Err(SIGN_IN_UNAVAILABLE.into())
}

#[tauri::command]
fn list_instances(app: AppHandle) -> Result<Vec<InstanceManifest>, String> {
    let dir = instances_dir(&app)?;
    let Ok(entries) = fs::read_dir(&dir) else { return Ok(Vec::new()) };
    let mut list: Vec<InstanceManifest> = entries
        .flatten()
        .filter_map(|e| read_manifest(&e.path().join(MANIFEST_FILE)))
        .collect();
    list.sort_by(|a, b| a.created_at.cmp(&b.created_at));
    Ok(list)
}

#[tauri::command]
fn create_instance(app: AppHandle, preset: String, name: String) -> Result<InstanceManifest, String> {
    let name = name.trim().to_string();
    if name.is_empty() || name.chars().count() > 48 {
        return Err("Instance names must be 1 to 48 characters.".into());
    }
    if !PRESETS.contains(&preset.as_str()) {
        return Err(format!("Unknown preset: {preset}"));
    }
    let ms = SystemTime::now().duration_since(UNIX_EPOCH).map_err(|e| e.to_string())?.as_millis();
    let id = format!("{}-{}", slug(&name), ms);
    let dir = instances_dir(&app)?.join(&id);
    // Each instance gets its own game directory; the player's .minecraft is never touched.
    fs::create_dir_all(dir.join("minecraft")).map_err(|e| format!("Couldn't create the instance folder: {e}"))?;
    let manifest = InstanceManifest {
        schema_version: 1,
        id,
        name,
        preset,
        minecraft: MINECRAFT_VERSION.into(),
        loader: Loader { kind: "fabric".into(), version: FABRIC_LOADER_VERSION.into() },
        mods: Vec::new(), // nothing is installed yet, so nothing is listed
        created_at: Some(iso_now(ms)),
        last_played_at: None,
    };
    let json = serde_json::to_string_pretty(&manifest).map_err(|e| e.to_string())?;
    let tmp = dir.join(format!("{MANIFEST_FILE}.tmp"));
    fs::write(&tmp, json).map_err(|e| format!("Couldn't save the instance: {e}"))?;
    fs::rename(&tmp, dir.join(MANIFEST_FILE)).map_err(|e| format!("Couldn't save the instance: {e}"))?;
    Ok(manifest)
}

#[tauri::command]
fn launch_instance(instance_id: String) -> Result<(), String> {
    let _ = instance_id;
    Err(LAUNCH_UNAVAILABLE.into())
}

#[tauri::command]
fn cancel_launch() {}

#[tauri::command]
fn recent_servers() -> Vec<Value> {
    Vec::new()
}

#[tauri::command]
fn last_practice() -> Option<Value> {
    None
}

fn main() {
    tauri::Builder::default()
        .invoke_handler(tauri::generate_handler![
            get_account,
            sign_in,
            list_instances,
            create_instance,
            launch_instance,
            cancel_launch,
            recent_servers,
            last_practice
        ])
        .run(tauri::generate_context!())
        .expect("error while running Stellar Launcher");
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn slug_is_safe_for_folder_names() {
        assert_eq!(slug("Crystal PvP"), "crystal-pvp");
        assert_eq!(slug("  ../Évil\\name!! "), "vil-name");
        assert_eq!(slug("???"), "instance");
    }

    #[test]
    fn iso_timestamps_are_utc() {
        assert_eq!(iso_now(0), "1970-01-01T00:00:00Z");
        assert_eq!(iso_now(1_765_670_400_000), "2025-12-14T00:00:00Z");
        assert_eq!(iso_now(951_782_400_000 + 86_399_000), "2000-02-29T23:59:59Z");
    }

    #[test]
    fn manifest_matches_the_ui_shape() {
        let m = InstanceManifest {
            schema_version: 1,
            id: "a-1".into(),
            name: "A".into(),
            preset: "pvp".into(),
            minecraft: MINECRAFT_VERSION.into(),
            loader: Loader { kind: "fabric".into(), version: FABRIC_LOADER_VERSION.into() },
            mods: vec![],
            created_at: None,
            last_played_at: None,
        };
        let v: Value = serde_json::to_value(&m).unwrap();
        assert_eq!(v["schemaVersion"], 1);
        assert_eq!(v["loader"]["type"], "fabric");
        assert!(v["lastPlayedAt"].is_null());
        assert!(v.get("createdAt").is_none());
    }
}
