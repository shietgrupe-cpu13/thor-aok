#pragma once

namespace HAL::Touch {
// Touching a resource with a worker selected should issue the work order.
constexpr bool OrderResource(bool selected_worker, bool resource, bool permitted) {
    return selected_worker && resource && permitted;
}
}
