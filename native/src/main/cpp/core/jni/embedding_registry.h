#ifndef INFERCORE_EMBEDDING_REGISTRY_H
#define INFERCORE_EMBEDDING_REGISTRY_H

#include "../embedding_engine.h"

#include <memory>

/*
 * A second single-slot registry, mirroring engine_registry, so the embedding
 * model can be resident alongside the chat model.
 */
namespace embedding_registry {

std::shared_ptr<embedding_engine> set(std::shared_ptr<embedding_engine> engine);

std::shared_ptr<embedding_engine> get();

std::shared_ptr<embedding_engine> reset();

} // namespace embedding_registry

#endif // INFERCORE_EMBEDDING_REGISTRY_H
