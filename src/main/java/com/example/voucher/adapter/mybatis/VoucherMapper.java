package com.example.voucher.adapter.mybatis;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL lives in resources/mapper/VoucherMapper.xml. */
@Mapper
public interface VoucherMapper {

    void insertVoucher(VoucherRow row);

    void insertLine(LineRow row);

    int updateState(VoucherRow row);

    VoucherRow selectById(@Param("id") long id);

    List<VoucherRow> selectByStatus(@Param("status") String status);

    List<LineRow> selectLines(@Param("voucherId") long voucherId);

    int countByReceiptKey(@Param("key") String key);

    List<StatusCount> countByStatus();
}
