
package com.domesticworker.management.controller;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.domesticworker.management.domain.Room;
import com.domesticworker.management.service.RoomService;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    @Autowired
    private RoomService roomService;

    // CREATE
    @PostMapping("/save")
    public ResponseEntity<String> saveRoom(@RequestBody Room room) {
        roomService.saveRoom(room);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body("Room saved successfully");
    }

   // READ ALL
@GetMapping("/all")
public List<Map<String, Object>> getAllRooms() {
    List<Map<String, Object>> result = new ArrayList<>();

    for (Room room : roomService.getAllRooms()) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", room.getId());
        data.put("roomNumber", room.getRoomNumber());
        data.put("name", room.getName());
        data.put("occupied", roomService.isRoomOccupied(room.getRoomNumber()));

        result.add(data);
    }

    return result;
}

// READ FREE ROOMS
@GetMapping("/free")
public List<Map<String, Object>> getFreeRooms() {
    List<Map<String, Object>> result = new ArrayList<>();

    for (Room room : roomService.getFreeRooms()) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", room.getId());
        data.put("roomNumber", room.getRoomNumber());
        data.put("name", room.getName());
        data.put("occupied", false);

        result.add(data);
    }

    return result;
}

    // READ ONE
    @GetMapping("/{id}")
    public ResponseEntity<?> getRoomById(@PathVariable UUID id) {
        Optional<Room> room = roomService.getRoomById(id);

        if (room.isPresent()) {
            return ResponseEntity.ok(room.get());
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body("The room with that id does not exist");
    }

    // UPDATE
    @PutMapping("/update/{id}")
    public ResponseEntity<?> updateRoom(
            @PathVariable UUID id,
            @RequestBody Room room) {

        Room updated = roomService.updateRoom(id, room);

        if (updated != null) {
            return ResponseEntity.ok(updated);
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body("The room with that id does not exist");
    }

    // DELETE
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> deleteRoom(@PathVariable UUID id) {
        String result = roomService.deleteRoom(id);

        if (result.equals("Room deleted successfully")) {
            return ResponseEntity.ok(result);
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(result);
    }
}
