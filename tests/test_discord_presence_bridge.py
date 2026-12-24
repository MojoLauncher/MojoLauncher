"""Host-side checks for the SDK adapter; these do not test Discord or Android."""
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BRIDGE = ROOT / 'app_mojo/src/main/jni/discord'


@unittest.skipUnless(shutil.which('g++'), 'C++ compiler required')
class DiscordPresenceBridgeTest(unittest.TestCase):
    def test_adapter_publishes_and_clears_without_connecting(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp)
            (path / 'discordpp.h').write_text(r'''
#pragma once
#include <cstdint>
#include <string>
#include <utility>
namespace discordpp {
extern uint64_t id;
extern int updates, clears, pumps;
extern std::string details;
enum class ActivityTypes { Playing };
enum class ActivityGamePlatforms { Android };
struct ClientResult {};
struct Activity {
 void SetType(ActivityTypes) {}
 void SetDetails(const char* value) { details = value; }
 void SetSupportedPlatforms(ActivityGamePlatforms) {}
};
struct Client {
 void SetApplicationId(uint64_t value) { id = value; }
 template<class F> void UpdateRichPresence(Activity, F) { ++updates; }
 void ClearRichPresence() { ++clears; }
};
inline void RunCallbacks() { ++pumps; }
}
''')
            (path / 'test.cpp').write_text(r'''
#include "presence.h"
#include <cassert>
#include <cstdint>
#include <string>
namespace discordpp {
uint64_t id = 0;
int updates = 0, clears = 0, pumps = 0;
std::string details;
}
int main() {
 orbit::Presence presence(123);
 assert(discordpp::id == 123);
 presence.update(false);
 assert(discordpp::details == "Using the launcher");
 presence.update(true);
 assert(discordpp::details == "Playing Minecraft");
 presence.pump(); presence.clear();
 assert(discordpp::updates == 2 && discordpp::pumps == 1 && discordpp::clears == 1);
}
''')
            executable = path / 'test'
            subprocess.run(['g++', '-std=c++17', '-I', str(path), '-I', str(BRIDGE),
                            str(BRIDGE / 'presence.cpp'), str(path / 'test.cpp'),
                            '-o', str(executable)], check=True)
            subprocess.run([str(executable)], check=True)
