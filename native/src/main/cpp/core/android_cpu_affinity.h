#ifndef INFERCORE_ANDROID_CPU_AFFINITY_H
#define INFERCORE_ANDROID_CPU_AFFINITY_H

#include <cstddef>
#include <vector>

namespace android_cpu_affinity {

std::vector<int> detect_cores_by_max_frequency();

std::vector<int> pick_top_cores(const std::vector<int>& ordered, int count);

void fill_ggml_cpu_mask(const std::vector<int>& core_ids, bool* cpumask, std::size_t cpumask_size);

} // namespace android_cpu_affinity

#endif // INFERCORE_ANDROID_CPU_AFFINITY_H
