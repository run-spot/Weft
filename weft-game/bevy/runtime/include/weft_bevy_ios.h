/*
 * The C ABI of libweft_bevy_runtime on iOS.
 *
 * Kotlin binds these declarations through `runtime/weft_bevy_ios.def` and calls them from
 * `BevyIosNative` in `iosMain`; the static library that implements them comes from
 * `runtime/scripts/build-ios.sh`. An app links `weft_bevy_runtime.xcframework` into the target that
 * hosts the game surface, so these are the symbols that must be present.
 *
 * One function is one transition of the surface: create it, resize it, pause and resume it, send it a
 * game message, destroy it. Reports travel back through the callback given to
 * `weft_bevy_ios_create`, from the render thread; the strings in it stay valid for the duration of
 * the call only, so a receiver copies what it keeps.
 */

#ifndef WEFT_BEVY_IOS_H
#define WEFT_BEVY_IOS_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/*
 * Report kinds the callback receives:
 *   0  ready      the first frame is on screen
 *   1  frame      `frames_per_second` and `frame_count` carry the statistics, a few times per second
 *   2  message    `first` is the target, `second` the method, `third` the payload
 *   3  error      `first` carries an operator-facing message
 * Kotlin declares the same numbers in `BevyIosNative`; both sides change together.
 */
typedef void (* WeftBevyIosEventCallback)(
    int32_t kind,
    float frames_per_second,
    int64_t frame_count,
    const char *first,
    const char *second,
    const char *third);

/* ABI version of this header, so a caller can check the library it linked. */
uint32_t weft_bevy_ios_abi_version(void);

/*
 * Starts the loop for `ui_view`, an `MTKView *` (a `UIView` whose layer is a `CAMetalLayer`) that the
 * caller keeps alive until `weft_bevy_ios_destroy` returns. `width`/`height` are the surface size in
 * physical pixels and `scale` the screen scale factor. `config_json` is the
 * `{"speed":…,"color":"…"}` document the scene reads once. Returns 1 when the loop started and 0 when
 * it refused, in which case the reason already went to `callback`.
 */
int32_t weft_bevy_ios_create(
    void *ui_view,
    double width,
    double height,
    double scale,
    const char *config_json,
    WeftBevyIosEventCallback callback);

/* Reports the new surface size in physical pixels; the loop applies it on its next frame. */
void weft_bevy_ios_resize(double width, double height);

/* Stops frame consumption while keeping the world. */
void weft_bevy_ios_pause(void);

/* Continues a paused loop. */
void weft_bevy_ios_resume(void);

/* Queues one game message; the schedule drains the queue once per frame. */
void weft_bevy_ios_send(const char *target, const char *method, const char *payload);

/* Stops the loop and joins its thread. The view may be released once this returns. */
void weft_bevy_ios_destroy(void);

/* 1 while a loop is running or paused in this process. */
int32_t weft_bevy_ios_is_running(void);

/* Version the library was built with; the pointer stays valid for the life of the process. */
const char *weft_bevy_ios_version(void);

#ifdef __cplusplus
}
#endif

#endif /* WEFT_BEVY_IOS_H */
