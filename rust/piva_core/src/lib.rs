//! Piva Search core: ranking and summarizing, with a JSON-over-JNI bridge for Android.

pub mod rank;
pub mod summarize;
mod text;

use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;

/// Runs `f` on a Java string. Returns null on bad input or a panic, so Kotlin can fall back.
fn bridge(mut env: JNIEnv, input: JString, f: fn(&str) -> Option<String>) -> jstring {
    let Ok(input) = env.get_string(&input).map(String::from) else {
        return std::ptr::null_mut();
    };
    std::panic::catch_unwind(|| f(&input))
        .ok()
        .flatten()
        .and_then(|out| env.new_string(out).ok())
        .map_or(std::ptr::null_mut(), |s| s.into_raw())
}

fn rank_json(input: &str) -> Option<String> {
    serde_json::to_string(&rank::rank(&serde_json::from_str(input).ok()?)).ok()
}

fn summarize_json(input: &str) -> Option<String> {
    serde_json::to_string(&summarize::summarize(&serde_json::from_str(input).ok()?)).ok()
}

#[no_mangle]
pub extern "system" fn Java_com_example_data_PivaNativeCore_nativeRank(
    env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    bridge(env, input, rank_json)
}

#[no_mangle]
pub extern "system" fn Java_com_example_data_PivaNativeCore_nativeSummarize(
    env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    bridge(env, input, summarize_json)
}
