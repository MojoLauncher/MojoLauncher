#include "presence.h"

#define DISCORDPP_IMPLEMENTATION
#include <discordpp.h>

namespace orbit {

struct Presence::Impl {
    discordpp::Client client;
};

Presence::Presence(uint64_t application_id) : impl_(new Impl) {
    impl_->client.SetApplicationId(application_id);
}

Presence::~Presence() = default;

void Presence::update(bool playing) {
    discordpp::Activity activity;
    activity.SetType(discordpp::ActivityTypes::Playing);
    activity.SetDetails(playing ? "Playing Minecraft" : "Using the launcher");
    activity.SetSupportedPlatforms(discordpp::ActivityGamePlatforms::Android);
    impl_->client.UpdateRichPresence(std::move(activity), [](const discordpp::ClientResult&) {});
}

void Presence::pump() {
    discordpp::RunCallbacks();
}

void Presence::clear() {
    impl_->client.ClearRichPresence();
}

}
