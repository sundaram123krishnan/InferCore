#include "android_cpu_affinity.h"

#include <android/log.h>
#include <algorithm>
#include <cerrno>
#include <cctype>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <sched.h>
#include <sstream>
#include <string>
#include <thread>
#include <unistd.h>

namespace {
    constexpr const char *kLogTag = "InferCoreAffinity";
    constexpr const char *kCpuSysfsRoot = "/sys/devices/system/cpu";

    struct CoreFreq {
        int core_id = -1;
        long max_freq_khz = 0;
    };

    int ParseCpuIdFromDirName(const std::string &name) {
        if (name.size() < 4 || name.rfind("cpu", 0) != 0) {
            return -1;
        }

        const std::string suffix = name.substr(3);
        if (suffix.empty()) {
            return -1;
        }

        for (const char c: suffix) {
            if (!std::isdigit(static_cast<unsigned char>(c))) {
                return -1;
            }
        }

        try {
            return std::stoi(suffix);
        } catch (...) {
            return -1;
        }
    }

    std::vector<int> DiscoverCpuIds() {
        std::vector<int> cpu_ids;
        std::error_code ec;

        for (const auto &entry: std::filesystem::directory_iterator(kCpuSysfsRoot, ec)) {
            if (ec) {
                break;
            }

            const std::string name = entry.path().filename().string();
            const int cpu_id = ParseCpuIdFromDirName(name);
            if (cpu_id >= 0) {
                cpu_ids.push_back(cpu_id);
            }
        }

        std::sort(cpu_ids.begin(), cpu_ids.end());
        cpu_ids.erase(std::unique(cpu_ids.begin(), cpu_ids.end()), cpu_ids.end());
        return cpu_ids;
    }

    bool ReadLongFile(const std::filesystem::path &path, long &out_value) {
        std::ifstream in(path);
        if (!in.is_open()) {
            return false;
        }

        in >> out_value;
        return !in.fail();
    }

    int EstimateTotalCpuCount(const std::vector<int> &discovered_cpu_ids) {
        if (!discovered_cpu_ids.empty()) {
            return static_cast<int>(discovered_cpu_ids.back() + 1);
        }

        const long conf = sysconf(_SC_NPROCESSORS_CONF);
        if (conf > 0) {
            return static_cast<int>(conf);
        }

        const auto hw = std::thread::hardware_concurrency();
        if (hw > 0) {
            return static_cast<int>(hw);
        }

        return 8;
    }

    std::string JoinCoreIds(const std::vector<int> &core_ids) {
        std::ostringstream oss;
        for (size_t i = 0; i < core_ids.size(); ++i) {
            if (i > 0) {
                oss << ',';
            }
            oss << core_ids[i];
        }
        return oss.str();
    }

    std::vector<int> BuildFallbackPerformanceCores(const std::vector<int> &cpu_ids) {
        const int total_cpus = EstimateTotalCpuCount(cpu_ids);
        const int start = std::max(0, total_cpus / 2);

        std::vector<int> fallback;
        for (int i = start; i < total_cpus; ++i) {
            fallback.push_back(i);
        }

        if (fallback.empty()) {
            fallback.push_back(std::max(0, total_cpus - 1));
        }

        __android_log_print(
                ANDROID_LOG_WARN,
                kLogTag,
                "Falling back to high core IDs due to blocked/unavailable cpufreq sysfs.  total_cpus=%d selected=[%s]",
                total_cpus,
                JoinCoreIds(fallback).c_str());

        return fallback;
    }
}

namespace android_cpu_affinity {

std::vector<int> DetectCoresByMaxFrequency() {
    const std::vector<int> cpu_ids = DiscoverCpuIds();
    std::vector<CoreFreq> entries;
    entries.reserve(cpu_ids.size());

    for (const int cpu_id: cpu_ids) {
        const std::filesystem::path freq_path =
                std::filesystem::path(kCpuSysfsRoot) /
                ("cpu" + std::to_string(cpu_id)) /
                "cpufreq" /
                "cpuinfo_max_freq";

        long max_freq_khz = 0;
        if (ReadLongFile(freq_path, max_freq_khz) && max_freq_khz > 0) {
            entries.push_back({cpu_id, max_freq_khz});
        }
    }

    if (entries.empty()) {
        return BuildFallbackPerformanceCores(cpu_ids);
    }

    std::sort(entries.begin(), entries.end(), [](const CoreFreq &a, const CoreFreq &b) {
        if (a.max_freq_khz != b.max_freq_khz) {
            return a.max_freq_khz > b.max_freq_khz;
        }
        return a.core_id > b.core_id;
    });

    std::vector<int> ordered;
    ordered.reserve(entries.size());

    for (const CoreFreq &entry: entries) {
        ordered.push_back(entry.core_id);
        __android_log_print(
                ANDROID_LOG_INFO,
                kLogTag,
                "Detected core=%d max_freq_khz=%ld",
                entry.core_id,
                entry.max_freq_khz);
    }

    __android_log_print(
            ANDROID_LOG_INFO,
            kLogTag,
            "Detected performance ordering: [%s]",
            JoinCoreIds(ordered).c_str());

    return ordered;
}

void FillGgmlCpuMask(const std::vector<int> &core_ids, bool *cpumask, const size_t cpumask_size) {
    if (!cpumask || cpumask_size == 0) {
        return;
    }

    for (size_t i = 0; i < cpumask_size; ++i) {
        cpumask[i] = false;
    }

    for (const int core_id: core_ids) {
        if (core_id >= 0 && static_cast<size_t>(core_id) < cpumask_size) {
            cpumask[static_cast<size_t>(core_id)] = true;
        }
    }

    __android_log_print(
            ANDROID_LOG_INFO,
            kLogTag,
            "Filled ggml cpumask with cores=[%s]",
            JoinCoreIds(core_ids).c_str());
}

} // namespace android_cpu_affinity
