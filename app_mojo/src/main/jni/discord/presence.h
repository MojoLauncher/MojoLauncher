#pragma once

#include <cstdint>
#include <memory>

namespace orbit {

// All methods must be called on the same thread, including destruction.
class Presence {
public:
    explicit Presence(uint64_t application_id);
    ~Presence();
    Presence(const Presence&) = delete;
    Presence& operator=(const Presence&) = delete;
    void update(bool playing);
    void pump();
    void clear();
private:
    struct Impl;
    std::unique_ptr<Impl> impl_;
};

}
