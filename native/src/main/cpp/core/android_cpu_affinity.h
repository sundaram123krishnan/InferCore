#ifndef INFERCORE_ANDROID_CPU_AFFINITY_H
#define INFERCORE_ANDROID_CPU_AFFINITY_H

#include <cstddef>
#include <vector>

namespace android_cpu_affinity {

std::vector<int> DetectCoresByMaxFrequency();

void FillGgmlCpuMask(const std::vector<int>& core_ids, bool* cpumask, size_t cpumask_size);

} // namespace android_cpu_affinity
// namespace android_cpu_affinity

#endif // INFERCORE_ANDROID_CPU_AFFINITY_H
