package org.gms.dao.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serial;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("hyper_skill_points")
public class HyperSkillPointsDO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.None)
    private Long characterId;

    private Integer points;

    private java.time.LocalDateTime updatedAt;
}
