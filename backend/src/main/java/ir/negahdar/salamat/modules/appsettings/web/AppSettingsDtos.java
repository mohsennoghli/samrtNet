package ir.negahdar.salamat.modules.appsettings.web;

import jakarta.validation.constraints.Size;

public final class AppSettingsDtos {

    private AppSettingsDtos() {
    }

    public record Response(String publicBaseUrl) {
    }

    public record Update(
            @Size(max = 500, message = "آدرس عمومی برنامه بیش از حد طولانی است")
            String publicBaseUrl) {
    }
}
