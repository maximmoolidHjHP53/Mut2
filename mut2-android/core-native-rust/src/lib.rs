use jni::objects::{JClass, JLongArray, JObjectArray, JString};
use jni::sys::{jlong, jobjectArray};
use jni::JNIEnv;
use std::collections::HashSet;

#[no_mangle]
pub extern "system" fn Java_com_mut2_core_sys_RustCoreBridge_nativeDedupeIds<'local>(
    mut env: JNIEnv<'local>, _class: JClass<'local>, ids: JObjectArray<'local>,
) -> jobjectArray {
    let len = env.get_array_length(&ids).unwrap_or(0);
    let mut seen = HashSet::with_capacity(len as usize);
    let mut out_vec = Vec::with_capacity(len as usize);
    for i in 0..len {
        if let Ok(obj) = env.get_object_array_element(&ids, i) {
            if let Ok(s) = env.get_string(&JString::from(obj)) {
                let val: String = s.into();
                if seen.insert(val.clone()) { out_vec.push(val); }
            }
        }
    }
    let cls = env.find_class("java/lang/String").unwrap();
    let empty = env.new_string("").unwrap();
    let arr = env.new_object_array(out_vec.len() as i32, cls, empty).unwrap();
    for (i, item) in out_vec.iter().enumerate() {
        if let Ok(js) = env.new_string(item) { let _ = env.set_object_array_element(&arr, i as i32, js); }
    }
    arr.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_mut2_core_sys_RustCoreBridge_nativeFilterActiveStoryAuthors<'local>(
    mut env: JNIEnv<'local>, _class: JClass<'local>, author_ids: JObjectArray<'local>, expires_at_ms: JLongArray<'local>, now_ms: jlong,
) -> jobjectArray {
    let count = env.get_array_length(&author_ids).unwrap_or(0).min(env.get_array_length(&expires_at_ms).unwrap_or(0)) as usize;
    let mut exp = vec![0i64; count];
    if count > 0 { let _ = env.get_long_array_region(&expires_at_ms, 0, &mut exp); }
    let mut seen = HashSet::with_capacity(count);
    let mut active = Vec::with_capacity(count);
    for i in 0..count {
        if exp[i] > now_ms {
            if let Ok(obj) = env.get_object_array_element(&author_ids, i as i32) {
                if let Ok(s) = env.get_string(&JString::from(obj)) {
                    let uid: String = s.into();
                    if seen.insert(uid.clone()) { active.push(uid); }
                }
            }
        }
    }
    let cls = env.find_class("java/lang/String").unwrap();
    let empty = env.new_string("").unwrap();
    let arr = env.new_object_array(active.len() as i32, cls, empty).unwrap();
    for (i, uid) in active.iter().enumerate() {
        if let Ok(js) = env.new_string(uid) { let _ = env.set_object_array_element(&arr, i as i32, js); }
    }
    arr.into_raw()
}
