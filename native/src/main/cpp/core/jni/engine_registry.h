#ifndef INFERCORE_ENGINE_REGISTRY_H
#define INFERCORE_ENGINE_REGISTRY_H

#include "../llm_engine.h"

#include <memory>

namespace engine_registry {

    std::shared_ptr<llm_engine> set(std::shared_ptr<llm_engine> engine);

    std::shared_ptr<llm_engine> get();

    std::shared_ptr<llm_engine> reset();

} // namespace engine_registry

#endif // INFERCORE_ENGINE_REGISTRY_H
