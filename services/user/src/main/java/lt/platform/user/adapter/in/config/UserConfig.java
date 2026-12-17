package lt.platform.user.adapter.in.config;

import java.util.List;
import lt.platform.common.events.EventDispatcher;
import lt.platform.common.events.EventHandler;
import lt.platform.user.application.CreateProfileOnRegistration;
import lt.platform.user.application.GetMyProfile;
import lt.platform.user.application.UpdateMyProfile;
import lt.platform.user.application.port.ProfileReader;
import lt.platform.user.application.port.ProfileWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class UserConfig {
    @Bean
    GetMyProfile getMyProfile(ProfileReader reader) {
        return new GetMyProfile(reader);
    }

    @Bean
    UpdateMyProfile updateMyProfile(ProfileReader reader, ProfileWriter writer) {
        return new UpdateMyProfile(reader, writer);
    }

    @Bean
    CreateProfileOnRegistration createProfileOnRegistration(ProfileWriter writer) {
        return new CreateProfileOnRegistration(writer);
    }

    @Bean
    EventDispatcher eventDispatcher(List<EventHandler> handlers) {
        return new EventDispatcher(handlers);
    }
}
