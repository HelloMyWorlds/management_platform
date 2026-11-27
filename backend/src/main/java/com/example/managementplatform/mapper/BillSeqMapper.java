package com.example.managementplatform.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface BillSeqMapper {

    @Select("SELECT next_no FROM mp_bill_seq WHERE year_num = #{year} FOR UPDATE")
    Integer selectForUpdate(@Param("year") int year);

    @Update("UPDATE mp_bill_seq SET next_no = #{nextNo} WHERE year_num = #{year}")
    int updateNext(@Param("year") int year, @Param("nextNo") int nextNo);

    @Insert("INSERT INTO mp_bill_seq (year_num, next_no) VALUES (#{year}, 1)")
    int insertYear(@Param("year") int year);
}
