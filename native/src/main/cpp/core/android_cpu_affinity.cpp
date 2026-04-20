#include "android_cpu_affinity.h"

#include <algorithm>
#include <android/log.h>
#include <cctype>
#include <filesystem>
#include <fstream>
#include <optional>
#include <sched.h>
#include <sstream>
#include <string>
#include <thread>
#include <unistd.h>


namespace {

constexpr const char *kLogTag       = "InferCoreAffinity";
constexpr const char *kCpuSysfsRoot = "/sys/devices/system/cpu";


struct core_freq {
    int  core_id      = -1;
    long max_freq_khz = 0;
};


std::optional<int> parse_cpu_id_from_dir_name(const std::string &name) {
    if (name.compare(0, 3, "cpu") != 0 || name.size() == 3) {
        return std::nullopt;
    }
    const std::string suffix = name.substr(3);
    const auto all_digits = std::all_of(suffix.begin(), suffix.end(),
                                        [](unsigned char c) { return std::isdigit(c); });
    if (!all_digits) {
        return std::nullopt;
    }
    try {
        return std::stoi(suffix);
    } catch (...) {
        return std::nullopt;
    }
}

std::vector<int> discover_cpu_ids() {
    std::vector<int> cpu_ids;
    std::error_code ec;

    for (const auto &entry : std::filesystem::directory_iterator(kCpuSysfsRoot, ec)) {
        if (ec) break;
        if (const auto id = parse_cpu_id_from_dir_name(entry.path().filename().string())) {
            cpu_ids.push_back(*id);
        }
    }

    std::sort(cpu_ids.begin(), cpu_ids.end());
    cpu_ids.erase(std::unique(cpu_ids.begin(), cpu_ids.end()), cpu_ids.end());
    return cpu_ids;
}

std::optional<long> read_long_file(const std::filesystem::path &path) {
    std::ifstream in(path);
    if (!in.is_open()) {
        return std::nullopt;
    }
    long value = 0;
    in >> value;
    if (in.fail()) {
        return std::nullopt;
    }
    return value;
}

std::optional<long> read_cpu_max_freq_khz(int cpu_id) {
    const auto path = std::filesystem::path(kCpuSysfsRoot)
                      / ("cpu" + std::to_string(cpu_id))
                      / "cpufreq"
                      / "cpuinfo_max_freq";
    const auto v = read_long_file(path);
    if (!v || *v <= 0) {
        return std::nullopt;
    }
    return v;
}

int estimate_total_cpu_count(const std::vector<int> &discovered) {
    if (!discovered.empty()) {
        return discovered.back() + 1;
    }
    if (const long conf = sysconf(_SC_NPROCESSORS_CONF); conf > 0) {
        return static_cast<int>(conf);
    }
    if (const auto hw = std::thread::hardware_concurrency(); hw > 0) {
        return static_cast<int>(hw);
    }
    return 8;
}

std::string join_core_ids(const std::vector<int> &core_ids) {
    std::ostringstream oss;
    for (size_t i = 0; i < core_ids.size(); ++i) {
        if (i > 0) oss << ',';
        oss << core_ids[i];
    }
    return oss.str();
}

std::vector<int> build_fallback_performance_cores(const std::vector<int> &cpu_ids) {
    const int total  = estimate_total_cpu_count(cpu_ids);
    const int start  = std::max(0, total / 2);

    std::vector<int> fallback;
    fallback.reserve(static_cast<size_t>(std::max(1, total - start)));
    for (int i = start; i < total; ++i) fallback.push_back(i);
    if (fallback.empty()) fallback.push_back(std::max(0, total - 1));

    __android_log_print(ANDROID_LOG_WARN, kLogTag,
                        "cpufreq unavailable — fallback cores=[%s] (total=%d)",
                        join_core_ids(fallback).c_str(), total);
    return fallback;
}

}


namespace android_cpu_affinity {

std::vector<int> detect_cores_by_max_frequency() {
    const auto cpu_ids = discover_cpu_ids();

    std::vector<core_freq> entries;
    entries.reserve(cpu_ids.size());
    for (const int cpu_id : cpu_ids) {
        if (const auto freq = read_cpu_max_freq_khz(cpu_id)) {
            entries.push_back({cpu_id, *freq});
        }
    }

    if (entries.empty()) {
        return build_fallback_performance_cores(cpu_ids);
    }

    std::sort(entries.begin(), entries.end(),
              [](const core_freq &a, const core_freq &b) {
                  if (a.max_freq_khz != b.max_freq_khz) return a.max_freq_khz > b.max_freq_khz;
                  return a.core_id > b.core_id;
              });

    std::vector<int> ordered;
    ordered.reserve(entries.size());
    for (const auto &e : entries) {
        ordered.push_back(e.core_id);
        __android_log_print(ANDROID_LOG_INFO, kLogTag,
                            "core=%d max_freq_khz=%ld", e.core_id, e.max_freq_khz);
    }
    __android_log_print(ANDROID_LOG_INFO, kLogTag,
                        "performance ordering: [%s]", join_core_ids(ordered).c_str());
    return ordered;
}

std::vector<int> pick_top_cores(const std::vector<int> &ordered, const int count) {
    std::vector<int> picked = ordered;
    if (count > 0 && static_cast<int>(picked.size()) > count) {
        picked.resize(static_cast<size_t>(count));
    }
    return picked;
}

void fill_ggml_cpu_mask(const std::vector<int> &core_ids,
                        bool *cpumask, const std::size_t cpumask_size) {
    if (!cpumask || cpumask_size == 0) return;

    std::fill(cpumask, cpumask + cpumask_size, false);
    for (const int id : core_ids) {
        if (id >= 0 && static_cast<std::size_t>(id) < cpumask_size) {
            cpumask[id] = true;
        }
    }

    __android_log_print(ANDROID_LOG_INFO, kLogTag,
                        "cpumask=[%s]", join_core_ids(core_ids).c_str());
}

} // namespace android_cpu_affinity
