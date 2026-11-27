package com.example.managementplatform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.managementplatform.entity.Bill;

import org.apache.ibatis.annotations.Select;

public interface BillMapper extends BaseMapper<Bill> {

    @Select("SELECT * FROM mp_bill WHERE id = #{id} FOR UPDATE")
    Bill selectForUpdate(Long id);
}
