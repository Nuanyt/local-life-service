package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 星级分布里的一项：某个分数有多少条
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScoreDistributionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    //分数 1~5
    private Integer score;

    //这个分数有多少条
    private Long count;
}
