#pragma once

namespace HAL::Touch {
// A moving friendly unit must not occlude a contextual target.
constexpr bool ContextCandidate(bool site, bool foreign, bool selected) {
    return site || (foreign && !selected);
}

// Touching a resource with a worker selected should issue the work order.
constexpr bool OrderResource(bool selected_worker, bool resource, bool permitted) {
    return selected_worker && resource && permitted;
}
}
