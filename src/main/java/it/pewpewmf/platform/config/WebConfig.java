package it.pewpewmf.platform.config;

import it.pewpewmf.platform.service.FotoProdottoService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final FotoProdottoService foto;

    public WebConfig(FotoProdottoService foto) {
        this.foto = foto;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/prodotti/**").addResourceLocations(foto.getResourceLocation());
    }
}
