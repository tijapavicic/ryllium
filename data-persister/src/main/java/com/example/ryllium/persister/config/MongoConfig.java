package com.example.ryllium.persister.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;

/**
 * MongoDB helper configuration.
 *
 * <p>The service primarily stores parsed records in a regular collection.
 * GridFS is exposed as an optional capability for future large binary storage.
 */
@Configuration
public class MongoConfig {

    @Bean
    public GridFsTemplate gridFsTemplate(MongoDatabaseFactory factory,
                                         MappingMongoConverter converter) {
        return new GridFsTemplate(factory, converter);
    }
}

