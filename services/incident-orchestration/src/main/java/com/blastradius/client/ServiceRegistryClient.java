package com.blastradius.client;

import com.blastradius.dto.BlastRadiusResult;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "service-registry", url = "${service-registry.url}")
public interface ServiceRegistryClient {

    @GetMapping("/api/blast-radius/{serviceId}")
    BlastRadiusResult getBlastRadius(@PathVariable("serviceId") Long serviceId,
                                     @RequestParam("depth") int depth);

    @GetMapping("/api/blast-radius/by-name/{serviceName}")
    BlastRadiusResult getBlastRadiusByName(@PathVariable("serviceName") String serviceName,
                                           @RequestParam("maxDepth") int maxDepth);
}