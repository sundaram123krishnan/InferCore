#ifndef INFERCORE_ANDROID_CPU_AFFINITY_H
#define INFERCORE_ANDROID_CPU_AFFINITY_H

#include <vector>
#include <cstddef>

namespace android_cpu_affinity {

std::vector<int> DetectCoresByMaxFrequency();

bool BindThreadToCores(const std::vector<int> &core_ids);

void FillGgmlCpuMask(const std::vector<int> &core_ids, bool *cpumask, size_t cpumask_size);

}
// namespace android_cpu_affinity

#endif // INFERCORE_ANDROID_CPU_AFFINITY_H
