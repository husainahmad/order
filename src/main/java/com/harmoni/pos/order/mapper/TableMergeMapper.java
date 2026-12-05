package com.harmoni.pos.order.mapper;

import com.harmoni.pos.order.model.TableMergeEvent;
import com.harmoni.pos.order.model.TableMergeLink;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TableMergeMapper {

    List<TableMergeLink> selectByStoreId(@Param("storeId") Integer storeId);

    TableMergeLink selectByMember(@Param("storeId") Integer storeId,
                                  @Param("memberTableNumber") String memberTableNumber);

    List<TableMergeLink> selectByMaster(@Param("storeId") Integer storeId,
                                        @Param("masterTableNumber") String masterTableNumber);

    int insertLink(TableMergeLink link);

    int deleteByMember(@Param("storeId") Integer storeId,
                       @Param("memberTableNumber") String memberTableNumber);

    int deleteByMaster(@Param("storeId") Integer storeId,
                       @Param("masterTableNumber") String masterTableNumber);

    int reparentMembers(@Param("storeId") Integer storeId,
                        @Param("oldMaster") String oldMaster,
                        @Param("newMaster") String newMaster);

    int insertEvent(TableMergeEvent event);
}
