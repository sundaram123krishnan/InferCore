FROM python:3.11-slim

RUN apt-get update && apt-get install -y \
    git \
    cmake \
    build-essential \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /work

RUN git clone https://github.com/ggerganov/llama.cpp.git

RUN pip install --upgrade pip \
    && pip install -r llama.cpp/requirements.txt

# Build ONLY the CLI tools (no python bindings, no GPU)
RUN cmake -S llama.cpp -B llama.cpp/build \
    && cmake --build llama.cpp/build -j$(nproc)

WORKDIR /work/llama.cpp

ENTRYPOINT ["/bin/bash"]
